package com.anticheat.engine;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import com.anticheat.model.RiskReport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * The core rule engine — orchestrates all analyzers and produces a RiskReport.
 *
 * Architecture:
 *   MovementAnalyzer ─┐
 *   AimAnalyzer       ├──► RuleEngine ──► RiskReport
 *   ActionRateAnalyzer┘
 *
 * Score is computed additively from all analyzer deltas,
 * then decayed toward 0 over time (clean players recover).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RuleEngine {

    private final MovementAnalyzer movementAnalyzer;
    private final AimAnalyzer aimAnalyzer;
    private final ActionRateAnalyzer actionRateAnalyzer;
    private final ProcessAnalyzer processAnalyzer;

    @Value("${detection.score-threshold.suspicious:35}")
    private double suspiciousThreshold;

    @Value("${detection.score-threshold.cheater:70}")
    private double cheaterThreshold;

    @Value("${detection.shadow-ban-threshold:80}")
    private double shadowBanThreshold;

    /**
     * Run all detection rules against an incoming event.
     * Returns a fully populated RiskReport.
     */
    public RiskReport evaluate(PlayerEvent event, PlayerState state) {
        List<String> allViolations = new ArrayList<>();

        // ─── Run each analyzer in parallel concept (called sequentially here,
        //     but each is @Async in DetectionEngine above) ───────────────────
        List<String> movementViolations = movementAnalyzer.analyze(event, state);
        List<String> aimViolations = aimAnalyzer.analyze(event, state);
        List<String> rateViolations = actionRateAnalyzer.analyze(event, state);
        List<String> processViolations = processAnalyzer.analyze(event, state);

        allViolations.addAll(movementViolations);
        allViolations.addAll(aimViolations);
        allViolations.addAll(rateViolations);
        allViolations.addAll(processViolations);

        // ─── Score calculation ─────────────────────────────────────────────
        double movementDelta = movementAnalyzer.calculateRiskDelta(event, state);
        double aimDelta = aimAnalyzer.calculateRiskDelta(event, state);
        double rateDelta = actionRateAnalyzer.calculateRiskDelta(event, state);
        double processDelta = processAnalyzer.calculateRiskDelta(event, state);

        // Apply score: carry existing score + new deltas with decay
        double currentScore = state.getRiskScore() != null ? state.getRiskScore() : 0.0;
        double newScore = computeNewScore(currentScore, movementDelta + aimDelta + rateDelta + processDelta);

        // ─── Determine risk level ──────────────────────────────────────────
        RiskReport.RiskLevel riskLevel = determineRiskLevel(newScore);
        boolean shadowBanned = state.getShadowBanned() != null && state.getShadowBanned()
                || newScore >= shadowBanThreshold;

        // ─── Determine action ──────────────────────────────────────────────
        RiskReport.ActionTaken action = determineAction(newScore, shadowBanned, !allViolations.isEmpty());

        // ─── Primary violation (most critical) ────────────────────────────
        String primaryViolation = allViolations.isEmpty() ? "NONE" : allViolations.get(0);

        log.debug("RuleEngine eval for {} — score: {:.1f}→{:.1f}, violations: {}",
            event.getPlayerId(), currentScore, newScore, allViolations.size());

        return RiskReport.builder()
                .reportId(UUID.randomUUID().toString())
                .playerId(event.getPlayerId())
                .matchId(event.getMatchId())
                .triggerEventId(event.getEventId())
                .riskScore(Math.round(newScore * 10.0) / 10.0)
                .riskLevel(riskLevel)
                .violations(allViolations)
                .primaryViolation(primaryViolation)
                .observedSpeed(event.getSpeed())
                .observedAps(event.getActionsPerSecond())
                .headshotRatio(state.getHeadshotRatio())
                .killsPerMinute(state.getKillsThisMinute())
                .actionTaken(action)
                .shadowBanned(shadowBanned)
                .build();
    }

    // ─── Private helpers ────────────────────────────────────────────────────

    /**
     * Score formula:
     *   new = (currentScore * 0.85) + delta
     *   Ensures scores decay over time for clean behavior,
     *   but spikes quickly on violations.
     */
    private double computeNewScore(double currentScore, double delta) {
        double decayed = currentScore * 0.85;
        double newScore = decayed + delta;
        return Math.max(0.0, Math.min(100.0, newScore));
    }

    private RiskReport.RiskLevel determineRiskLevel(double score) {
        if (score >= cheaterThreshold) return RiskReport.RiskLevel.CHEATER;
        if (score >= suspiciousThreshold) return RiskReport.RiskLevel.SUSPICIOUS;
        return RiskReport.RiskLevel.CLEAN;
    }

    private RiskReport.ActionTaken determineAction(double score, boolean shadowBanned, boolean hasViolations) {
        if (score >= 90.0) return RiskReport.ActionTaken.BANNED;
        if (shadowBanned) return RiskReport.ActionTaken.SHADOW_BANNED;
        if (score >= cheaterThreshold) return RiskReport.ActionTaken.MATCH_ISOLATED;
        if (hasViolations) return RiskReport.ActionTaken.FLAGGED;
        return RiskReport.ActionTaken.NONE;
    }
}

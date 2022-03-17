package com.anticheat.service;

import com.anticheat.engine.RuleEngine;
import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import com.anticheat.model.RiskReport;
import com.anticheat.repository.ClickHouseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;

/**
 * Core detection engine — processes incoming events asynchronously using a thread pool.
 *
 * Pipeline per event:
 *   1. Load/create player state from Redis
 *   2. Update state with event data
 *   3. Run rule engine → RiskReport
 *   4. Update risk score in Redis
 *   5. Conditionally flag / shadow-ban
 *   6. Send alert via WebSocket
 *   7. Persist report to ClickHouse
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DetectionEngine {

    private final RuleEngine ruleEngine;
    private final PlayerStateService playerStateService;
    private final AlertService alertService;
    private final ClickHouseRepository clickHouseRepository;

    @Value("${detection.score-threshold.suspicious:35}")
    private double suspiciousThreshold;

    @Value("${detection.score-threshold.cheater:70}")
    private double cheaterThreshold;

    @Value("${detection.shadow-ban-threshold:80}")
    private double shadowBanThreshold;

    /**
     * Process a single player event asynchronously.
     * This is the main entry point from the EventController.
     * Runs on "detectionExecutor" thread pool (configured in AppConfig).
     */
    @Async("detectionExecutor")
    public CompletableFuture<RiskReport> processEvent(PlayerEvent event) {
        long startTime = System.currentTimeMillis();

        try {
            // Step 1: Load/create player state
            PlayerState state = playerStateService.getOrCreateState(
                event.getPlayerId(), event.getMatchId());

            // Step 2: Update state with this event's data
            playerStateService.updateStateFromEvent(state, event);

            // Step 3: Run rule engine
            RiskReport report = ruleEngine.evaluate(event, state);

            // Step 4: Update risk score
            playerStateService.updateRiskScore(state, report.getRiskScore());

            // Step 5: Take action based on result
            if (report.getRiskScore() >= shadowBanThreshold && !Boolean.TRUE.equals(state.getShadowBanned())) {
                playerStateService.shadowBan(state);
            } else if (!report.getViolations().isEmpty()) {
                playerStateService.flagPlayer(state, report.getPrimaryViolation());
            }

            // Step 6: Alert dashboard if suspicious or above
            if (report.getRiskScore() >= suspiciousThreshold || !report.getViolations().isEmpty()) {
                alertService.sendAlert(report);
                alertService.sendPlayerUpdate(state);
            }

            // Step 7: Persist to ClickHouse (only if there's something notable)
            if (report.getRiskScore() >= suspiciousThreshold || !report.getViolations().isEmpty()) {
                clickHouseRepository.saveReport(report);
                clickHouseRepository.saveEvent(event);
            }

            long elapsed = System.currentTimeMillis() - startTime;
            log.debug("Event processed in {}ms — player: {}, score: {:.1f}",
                elapsed, event.getPlayerId(), report.getRiskScore());

            return CompletableFuture.completedFuture(report);

        } catch (Exception e) {
            log.error("Error processing event {} for player {}: {}",
                event.getEventId(), event.getPlayerId(), e.getMessage(), e);
            return CompletableFuture.failedFuture(e);
        }
    }
}

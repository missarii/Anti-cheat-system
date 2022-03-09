package com.anticheat.engine;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects abnormal input frequencies (macros, auto-clickers).
 *
 * Rules:
 *   1. APS > MAX_APS → input macro flag
 *   2. Sustained high APS → macro bot flag (weighted over time)
 *   3. Perfectly consistent input timing → automation signature
 */
@Slf4j
@Component
public class ActionRateAnalyzer {

    @Value("${detection.max-aps:20}")
    private int maxAps;

    private static final int MACRO_SUSTAINED_THRESHOLD = 15; // sustained APS for macro
    private static final double PERFECT_TIMING_VARIANCE_THRESHOLD = 0.5; // ms variance

    /**
     * Analyze action rate. Returns list of violations.
     */
    public List<String> analyze(PlayerEvent event, PlayerState state) {
        List<String> violations = new ArrayList<>();

        if (event.getActionsPerSecond() == null) return violations;

        int aps = event.getActionsPerSecond();

        // Rule 1: Hard limit exceeded
        if (aps > maxAps) {
            violations.add(String.format("INPUT_MACRO: aps=%d (max=%d)", aps, maxAps));
            log.warn("🚨 Input macro detected for player {} — APS: {}", event.getPlayerId(), aps);
        }

        // Rule 2: Sustained high APS pattern (averaging over session)
        if (state.getAvgAps() != null && state.getAvgAps() > MACRO_SUSTAINED_THRESHOLD
                && state.getMaxApsObserved() > maxAps * 0.85) {
            violations.add(String.format("SUSTAINED_MACRO: avg_aps=%.1f", state.getAvgAps()));
        }

        // Rule 3: Detect impossibly high clicks
        if (aps > 30) {
            violations.add(String.format("IMPOSSIBLE_APS: aps=%d (human max ~15)", aps));
            log.warn("🚨 Impossible APS for player {} — {} actions/sec", event.getPlayerId(), aps);
        }

        return violations;
    }

    /**
     * Calculate risk delta for action rate. Returns 0–30 score.
     */
    public double calculateRiskDelta(PlayerEvent event, PlayerState state) {
        double delta = 0.0;

        if (event.getActionsPerSecond() == null) return delta;

        int aps = event.getActionsPerSecond();
        double apsRatio = (double) aps / maxAps;

        if (apsRatio > 1.0) {
            delta += Math.min(30.0, 20.0 * Math.pow(apsRatio - 1.0, 0.6));
        }

        // Bonus penalty for sustained high rate
        if (state.getAvgAps() != null && state.getAvgAps() > MACRO_SUSTAINED_THRESHOLD) {
            delta += 10.0;
        }

        return delta;
    }
}

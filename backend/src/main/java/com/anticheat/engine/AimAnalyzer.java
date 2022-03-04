package com.anticheat.engine;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Detects aimbot behavior by analyzing:
 *   1. Kill rate per minute (kill feed analysis)
 *   2. Headshot ratio (aimbot locks to head)
 *   3. Aim snap angles (aimbot produces unnatural aim deltas)
 */
@Slf4j
@Component
public class AimAnalyzer {

    @Value("${detection.max-kill-rate:5}")
    private int maxKillRate; // kills per minute

    @Value("${detection.max-headshot-ratio:0.95}")
    private double maxHeadshotRatio;

    // Snap threshold: angle change > X degrees in single frame = aimbot snap
    private static final double AIM_SNAP_THRESHOLD_DEGREES = 60.0;

    /**
     * Analyze aim and kill data. Returns violations.
     */
    public List<String> analyze(PlayerEvent event, PlayerState state) {
        List<String> violations = new ArrayList<>();

        // Rule 1: Kill rate
        if (state.getKillsThisMinute() != null && state.getKillsThisMinute() > maxKillRate) {
            violations.add(String.format("KILL_RATE: %d kills/min (max=%d)",
                state.getKillsThisMinute(), maxKillRate));
            log.warn("🚨 Abnormal kill rate for player {} — {} kills/min",
                event.getPlayerId(), state.getKillsThisMinute());
        }

        // Rule 2: Headshot ratio (only meaningful after 5+ kills)
        if (state.getTotalKills() != null && state.getTotalKills() >= 5) {
            double hsRatio = state.getHeadshotRatio();
            if (hsRatio > maxHeadshotRatio) {
                violations.add(String.format("AIMBOT_HEADSHOT: hs_ratio=%.2f (max=%.2f)",
                    hsRatio, maxHeadshotRatio));
                log.warn("🚨 Aimbot headshot ratio for player {} — {:.1%}", event.getPlayerId(), hsRatio);
            }
        }

        // Rule 3: Aim snap detection
        if (event.getAimAngleDelta() != null && event.getAimAngleDelta() > AIM_SNAP_THRESHOLD_DEGREES) {
            violations.add(String.format("AIM_SNAP: delta=%.1f° in single frame", event.getAimAngleDelta()));
            log.warn("🚨 Aim snap detected for player {} — {}°", event.getPlayerId(), event.getAimAngleDelta());
        }

        return violations;
    }

    /**
     * Calculate risk delta from aim patterns. Returns 0–40 score.
     */
    public double calculateRiskDelta(PlayerEvent event, PlayerState state) {
        double delta = 0.0;

        // Kill rate contribution
        if (state.getKillsThisMinute() != null && state.getKillsThisMinute() > 0) {
            double killRatio = (double) state.getKillsThisMinute() / maxKillRate;
            if (killRatio > 1.0) {
                delta += Math.min(25.0, 15.0 * Math.log1p(killRatio - 1.0) * 3);
            }
        }

        // Headshot ratio contribution
        if (state.getTotalKills() != null && state.getTotalKills() >= 5) {
            double hsRatio = state.getHeadshotRatio();
            if (hsRatio > 0.7) {
                delta += Math.min(30.0, (hsRatio - 0.7) * 100.0);
            }
        }

        // Aim snap contribution
        if (event.getAimAngleDelta() != null && event.getAimAngleDelta() > AIM_SNAP_THRESHOLD_DEGREES) {
            delta += Math.min(20.0, (event.getAimAngleDelta() - AIM_SNAP_THRESHOLD_DEGREES) / 5.0);
        }

        return delta;
    }
}

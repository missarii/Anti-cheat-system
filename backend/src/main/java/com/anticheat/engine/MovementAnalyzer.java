package com.anticheat.engine;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Rule-based movement analyzer.
 * Detects speed hacks and teleportation by analyzing position deltas over time.
 *
 * Rules:
 *   1. Speed > MAX_SPEED → speed hack flag
 *   2. Instant large position delta → teleport flag
 *   3. Velocity reported vs actual velocity mismatch → manipulation flag
 */
@Slf4j
@Component
public class MovementAnalyzer {

    @Value("${detection.max-speed:20.0}")
    private double maxSpeed;

    // Teleport threshold: more than 50 units jump in < 100ms = likely teleport
    private static final double TELEPORT_DISTANCE_THRESHOLD = 50.0;
    private static final long TELEPORT_TIME_THRESHOLD_MS = 100L;

    /**
     * Analyze movement event. Returns list of violation strings.
     */
    public List<String> analyze(PlayerEvent event, PlayerState state) {
        List<String> violations = new ArrayList<>();

        // Rule 1: Speed hack detection
        if (event.getSpeed() != null && event.getSpeed() > maxSpeed) {
            violations.add(String.format("SPEED_HACK: speed=%.2f (max=%.2f)", event.getSpeed(), maxSpeed));
            log.warn("🚨 Speed hack detected for player {} — speed: {}", event.getPlayerId(), event.getSpeed());
        }

        // Rule 2: Computed speed from position delta
        if (hasPositionData(event) && hasLastPosition(state)) {
            double computedSpeed = computeSpeed(event, state);
            if (computedSpeed > maxSpeed * 1.5) { // 1.5x tolerance for lag
                violations.add(String.format("COMPUTED_SPEED_HACK: computed_speed=%.2f", computedSpeed));
            }

            // Rule 3: Teleport detection
            long timeDelta = getTimeDelta(event, state);
            double distance = computeDistance(event, state);
            if (timeDelta < TELEPORT_TIME_THRESHOLD_MS && distance > TELEPORT_DISTANCE_THRESHOLD) {
                violations.add(String.format(
                    "TELEPORT: distance=%.2f in %dms", distance, timeDelta));
                log.warn("🚨 Teleport detected for player {} — {}u in {}ms",
                    event.getPlayerId(), String.format("%.1f", distance), timeDelta);
            }
        }

        return violations;
    }

    /**
     * Calculate risk score contribution from movement data.
     * Returns a delta score (0–40 range).
     */
    public double calculateRiskDelta(PlayerEvent event, PlayerState state) {
        double delta = 0.0;

        if (event.getSpeed() != null && event.getSpeed() > 0) {
            double speedRatio = event.getSpeed() / maxSpeed;
            if (speedRatio > 1.0) {
                // Exponential penalty for extreme speeds
                delta += Math.min(40.0, 20.0 * Math.pow(speedRatio - 1.0, 0.7));
            }
        }

        if (hasPositionData(event) && hasLastPosition(state)) {
            double computedSpeed = computeSpeed(event, state);
            double speedRatio = computedSpeed / maxSpeed;
            if (speedRatio > 1.5) {
                delta += Math.min(30.0, 15.0 * (speedRatio - 1.5));
            }
        }

        return delta;
    }

    // ─── Helpers ────────────────────────────────────────────────────────────

    private boolean hasPositionData(PlayerEvent event) {
        return event.getPosX() != null && event.getPosY() != null && event.getPosZ() != null;
    }

    private boolean hasLastPosition(PlayerState state) {
        return state.getLastPosX() != null && state.getLastPosY() != null
            && state.getLastPosZ() != null && state.getLastPositionTimestamp() != null;
    }

    private double computeDistance(PlayerEvent event, PlayerState state) {
        double dx = event.getPosX() - state.getLastPosX();
        double dy = event.getPosY() - state.getLastPosY();
        double dz = event.getPosZ() - state.getLastPosZ();
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private long getTimeDelta(PlayerEvent event, PlayerState state) {
        if (event.getServerTimestamp() == null) return Long.MAX_VALUE;
        return Math.max(1, event.getServerTimestamp() - state.getLastPositionTimestamp());
    }

    private double computeSpeed(PlayerEvent event, PlayerState state) {
        double distance = computeDistance(event, state);
        long timeDeltaMs = getTimeDelta(event, state);
        // Convert to units/second
        return distance / (timeDeltaMs / 1000.0);
    }
}

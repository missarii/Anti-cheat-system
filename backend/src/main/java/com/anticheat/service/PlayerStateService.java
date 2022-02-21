package com.anticheat.service;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;

/**
 * Manages player session state in Redis.
 *
 * Redis Key Schema:
 *   player:state:{playerId}     → PlayerState JSON (TTL: 4h)
 *   player:kills:{playerId}     → kill counter (TTL: 60s rolling window)
 *   player:aps:{playerId}       → APS counter  (TTL: 1s rolling window)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PlayerStateService {

    private final RedisTemplate<String, Object> genericRedisTemplate;
    private final ObjectMapper redisObjectMapper;

    private static final String STATE_KEY_PREFIX = "player:state:";
    private static final String KILL_KEY_PREFIX = "player:kills:";
    private static final Duration STATE_TTL = Duration.ofHours(4);
    private static final Duration KILL_WINDOW_TTL = Duration.ofMinutes(1);

    /**
     * Get or create player state from Redis.
     */
    public PlayerState getOrCreateState(String playerId, String matchId) {
        String key = STATE_KEY_PREFIX + playerId;
        Object raw = genericRedisTemplate.opsForValue().get(key);

        if (raw != null) {
            try {
                return redisObjectMapper.convertValue(raw, PlayerState.class);
            } catch (Exception e) {
                log.warn("Failed to deserialize player state for {}, creating fresh", playerId, e);
            }
        }

        PlayerState newState = PlayerState.builder()
                .playerId(playerId)
                .matchId(matchId)
                .build();
        saveState(newState);
        log.debug("Created new player state for {}", playerId);
        return newState;
    }

    /**
     * Update player state after processing an event.
     */
    public void updateStateFromEvent(PlayerState state, PlayerEvent event) {
        state.setLastActivity(Instant.now());

        // Update position tracking
        if (event.getPosX() != null) {
            state.setLastPosX(event.getPosX());
            state.setLastPosY(event.getPosY());
            state.setLastPosZ(event.getPosZ());
            state.setLastPositionTimestamp(event.getServerTimestamp() != null
                ? event.getServerTimestamp()
                : System.currentTimeMillis());
        }

        // Update speed tracking
        if (event.getSpeed() != null) {
            double currentMax = state.getMaxSpeedObserved() != null ? state.getMaxSpeedObserved() : 0.0;
            state.setMaxSpeedObserved(Math.max(currentMax, event.getSpeed()));

            // Rolling average
            double currentAvg = state.getAvgSpeed() != null ? state.getAvgSpeed() : 0.0;
            state.setAvgSpeed(currentAvg * 0.9 + event.getSpeed() * 0.1);
        }

        // Update APS tracking
        if (event.getActionsPerSecond() != null) {
            int currentMax = state.getMaxApsObserved() != null ? state.getMaxApsObserved() : 0;
            state.setMaxApsObserved(Math.max(currentMax, event.getActionsPerSecond()));

            double currentAvg = state.getAvgAps() != null ? state.getAvgAps() : 0.0;
            state.setAvgAps(currentAvg * 0.9 + event.getActionsPerSecond() * 0.1);
        }

        // Update kill tracking
        if (Boolean.TRUE.equals(event.getIsKill())) {
            state.setTotalKills(nullSafe(state.getTotalKills()) + 1);

            // Increment kill counter in Redis with rolling 1-minute window
            String killKey = KILL_KEY_PREFIX + state.getPlayerId();
            Long killCount = genericRedisTemplate.opsForValue().increment(killKey);
            genericRedisTemplate.expire(killKey, KILL_WINDOW_TTL);
            state.setKillsThisMinute(killCount != null ? killCount.intValue() : 0);
        }

        if (Boolean.TRUE.equals(event.getIsHeadshot())) {
            state.setHeadshotKills(nullSafe(state.getHeadshotKills()) + 1);
        }
        if (event.getEventType() == PlayerEvent.EventType.SHOOT) {
            state.setTotalShots(nullSafe(state.getTotalShots()) + 1);
        }
        
        // Update OS telemetry
        if (event.getCursorSpeedX() != null && event.getCursorSpeedY() != null) {
            double totalSpeed = Math.sqrt(
                Math.pow(event.getCursorSpeedX(), 2) + Math.pow(event.getCursorSpeedY(), 2)
            );
            double currentMaxCursor = state.getMaxCursorSpeed() != null ? state.getMaxCursorSpeed() : 0.0;
            state.setMaxCursorSpeed(Math.max(currentMaxCursor, totalSpeed));
            
            double currentAvgCursor = state.getAvgCursorSpeed() != null ? state.getAvgCursorSpeed() : 0.0;
            state.setAvgCursorSpeed(currentAvgCursor * 0.9 + totalSpeed * 0.1);
        }
        
        if (event.getActiveWindow() != null) {
            state.setLastActiveWindow(event.getActiveWindow());
        }

        saveState(state);
    }

    /**
     * Update risk score and status in player state.
     */
    public void updateRiskScore(PlayerState state, double newScore) {
        state.setRiskScore(newScore);
        state.setStatus(determineStatus(newScore));
        saveState(state);
    }

    /**
     * Flag a player with a violation reason.
     */
    public void flagPlayer(PlayerState state, String reason) {
        state.setTotalFlags(nullSafe(state.getTotalFlags()) + 1);
        state.setLastFlagReason(reason);
        state.setLastFlaggedAt(Instant.now());
        state.setStatus(PlayerState.PlayerStatus.FLAGGED);
        saveState(state);
        log.info("🚩 Player {} flagged — reason: {}", state.getPlayerId(), reason);
    }

    /**
     * Shadow ban a player.
     */
    public void shadowBan(PlayerState state) {
        state.setShadowBanned(true);
        state.setStatus(PlayerState.PlayerStatus.BANNED);
        saveState(state);
        log.warn("☠️  Player {} shadow-banned", state.getPlayerId());
    }

    /**
     * Clear a player's ban (admin action).
     */
    public void clearBan(String playerId) {
        String key = STATE_KEY_PREFIX + playerId;
        Object raw = genericRedisTemplate.opsForValue().get(key);
        if (raw != null) {
            PlayerState state = redisObjectMapper.convertValue(raw, PlayerState.class);
            state.setShadowBanned(false);
            state.setStatus(PlayerState.PlayerStatus.CLEAN);
            state.setRiskScore(0.0);
            state.setTotalFlags(0);
            saveState(state);
            log.info("✅ Player {} ban cleared by admin", playerId);
        }
    }

    public void saveState(PlayerState state) {
        String key = STATE_KEY_PREFIX + state.getPlayerId();
        genericRedisTemplate.opsForValue().set(key, state, STATE_TTL);
    }

    // ─── Helpers ────────────────────────────────────────────────────────────

    private PlayerState.PlayerStatus determineStatus(double score) {
        if (score >= 70) return PlayerState.PlayerStatus.FLAGGED;
        if (score >= 35) return PlayerState.PlayerStatus.SUSPICIOUS;
        return PlayerState.PlayerStatus.CLEAN;
    }

    private int nullSafe(Integer val) {
        return val != null ? val : 0;
    }
}

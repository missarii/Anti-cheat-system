package com.anticheat.service;

import com.anticheat.model.PlayerState;
import com.anticheat.model.RiskReport;
import com.anticheat.repository.ClickHouseRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Provides aggregated statistics for the admin dashboard.
 * Queries both Redis (live) and ClickHouse (historical).
 * Broadcasts stats updates to dashboard every 5 seconds.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RiskScoringService {

    private final RedisTemplate<String, Object> genericRedisTemplate;
    private final ClickHouseRepository clickHouseRepository;
    private final AlertService alertService;
    private final ObjectMapper redisObjectMapper;

    /**
     * Scheduled task: broadcast live stats to dashboard every 5 seconds.
     */
    @Scheduled(fixedDelay = 5000)
    public void broadcastLiveStats() {
        try {
            Map<String, Object> stats = getLiveStats();
            alertService.sendStatsUpdate(stats);
        } catch (Exception e) {
            log.warn("Error broadcasting live stats: {}", e.getMessage());
        }
    }

    /**
     * Get live stats from Redis.
     */
    public Map<String, Object> getLiveStats() {
        Map<String, Object> stats = new HashMap<>();

        // Count active players (all state keys)
        Set<String> keys = genericRedisTemplate.keys("player:state:*");
        int activePlayers = keys != null ? keys.size() : 0;

        // Aggregate risk data
        int cleanCount = 0, suspiciousCount = 0, cheaterCount = 0, bannedCount = 0;
        List<Map<String, Object>> topSuspects = new ArrayList<>();

        if (keys != null) {
            for (String key : keys) {
                try {
                    Object raw = genericRedisTemplate.opsForValue().get(key);
                    if (raw == null) continue;

                    PlayerState state = redisObjectMapper.convertValue(raw, PlayerState.class);
                    double score = state.getRiskScore() != null ? state.getRiskScore() : 0.0;

                    if (Boolean.TRUE.equals(state.getShadowBanned())) {
                        bannedCount++;
                    } else if (score >= 70) {
                        cheaterCount++;
                    } else if (score >= 35) {
                        suspiciousCount++;
                    } else {
                        cleanCount++;
                    }

                    // Collect top suspects for dashboard list
                    if (score >= 35) {
                        Map<String, Object> suspectInfo = new HashMap<>();
                        suspectInfo.put("playerId", state.getPlayerId());
                        suspectInfo.put("riskScore", score);
                        suspectInfo.put("status", state.getStatus());
                        suspectInfo.put("flags", state.getTotalFlags());
                        suspectInfo.put("lastFlagReason", state.getLastFlagReason());
                        suspectInfo.put("shadowBanned", state.getShadowBanned());
                        suspectInfo.put("matchId", state.getMatchId());
                        suspectInfo.put("maxSpeed", state.getMaxSpeedObserved());
                        suspectInfo.put("avgAps", state.getAvgAps());
                        suspectInfo.put("headshotRatio", state.getHeadshotRatio());
                        suspectInfo.put("lastActiveWindow", state.getLastActiveWindow());
                        suspectInfo.put("avgCursorSpeed", state.getAvgCursorSpeed());
                        topSuspects.add(suspectInfo);
                    }
                } catch (Exception e) {
                    log.trace("Failed to parse state for key {}", key);
                }
            }
        }

        // Sort suspects by risk score descending
        topSuspects.sort((a, b) ->
            Double.compare((Double) b.get("riskScore"), (Double) a.get("riskScore")));

        stats.put("activePlayers", activePlayers);
        stats.put("cleanPlayers", cleanCount);
        stats.put("suspiciousPlayers", suspiciousCount);
        stats.put("cheaterPlayers", cheaterCount);
        stats.put("bannedPlayers", bannedCount);
        stats.put("topSuspects", topSuspects.subList(0, Math.min(20, topSuspects.size())));
        stats.put("timestamp", System.currentTimeMillis());

        return stats;
    }

    /**
     * Get full player analytics from ClickHouse.
     */
    public List<Map<String, Object>> getPlayerHistory(String playerId) {
        return clickHouseRepository.getPlayerReportHistory(playerId);
    }

    /**
     * Get recent alerts from ClickHouse.
     */
    public List<Map<String, Object>> getRecentAlerts(int limit) {
        return clickHouseRepository.getRecentReports(limit);
    }

    /**
     * Get heatmap data — distribution of cheating by violation type.
     */
    public Map<String, Object> getViolationHeatmap() {
        return clickHouseRepository.getViolationDistribution();
    }
}

package com.anticheat.controller;

import com.anticheat.model.PlayerState;
import com.anticheat.service.PlayerStateService;
import com.anticheat.service.RiskScoringService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Admin REST API for dashboard operations.
 *
 * Endpoints:
 *   GET  /api/admin/stats          — live system stats
 *   GET  /api/admin/suspects        — list of suspicious players
 *   GET  /api/admin/player/{id}     — player details and history
 *   POST /api/admin/ban/{id}        — shadow-ban a player
 *   POST /api/admin/unban/{id}      — lift shadow-ban
 *   GET  /api/admin/alerts          — recent alerts from ClickHouse
 *   GET  /api/admin/heatmap         — violation heatmap data
 */
@Slf4j
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class AdminController {

    private final PlayerStateService playerStateService;
    private final RiskScoringService riskScoringService;

    /**
     * Live system stats — active players, risk distribution.
     */
    @GetMapping("/stats")
    public ResponseEntity<Map<String, Object>> getStats() {
        return ResponseEntity.ok(riskScoringService.getLiveStats());
    }

    /**
     * Get player state and full report history.
     */
    @GetMapping("/player/{playerId}")
    public ResponseEntity<Map<String, Object>> getPlayerDetails(@PathVariable String playerId) {
        PlayerState state = playerStateService.getOrCreateState(playerId, "");
        List<Map<String, Object>> history = riskScoringService.getPlayerHistory(playerId);

        return ResponseEntity.ok(Map.of(
            "state", state,
            "history", history,
            "historyCount", history.size()
        ));
    }

    /**
     * Shadow-ban a player manually.
     */
    @PostMapping("/ban/{playerId}")
    public ResponseEntity<Map<String, Object>> banPlayer(@PathVariable String playerId) {
        PlayerState state = playerStateService.getOrCreateState(playerId, "");
        playerStateService.shadowBan(state);
        log.info("👮 Admin manually shadow-banned player {}", playerId);
        return ResponseEntity.ok(Map.of(
            "status", "shadow_banned",
            "playerId", playerId,
            "message", "Player " + playerId + " has been shadow-banned"
        ));
    }

    /**
     * Lift ban on a player.
     */
    @PostMapping("/unban/{playerId}")
    public ResponseEntity<Map<String, Object>> unbanPlayer(@PathVariable String playerId) {
        playerStateService.clearBan(playerId);
        log.info("✅ Admin lifted ban on player {}", playerId);
        return ResponseEntity.ok(Map.of(
            "status", "unbanned",
            "playerId", playerId,
            "message", "Player " + playerId + " ban has been lifted"
        ));
    }

    /**
     * Get recent alerts from analytics.
     */
    @GetMapping("/alerts")
    public ResponseEntity<List<Map<String, Object>>> getAlerts(
            @RequestParam(defaultValue = "50") int limit) {
        return ResponseEntity.ok(riskScoringService.getRecentAlerts(limit));
    }

    /**
     * Get violation heatmap data.
     */
    @GetMapping("/heatmap")
    public ResponseEntity<Map<String, Object>> getHeatmap() {
        return ResponseEntity.ok(riskScoringService.getViolationHeatmap());
    }

    /**
     * Health check endpoint.
     */
    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> health() {
        return ResponseEntity.ok(Map.of(
            "status", "UP",
            "service", "Anti-Cheat Detection System",
            "version", "1.0.0",
            "timestamp", System.currentTimeMillis()
        ));
    }
}

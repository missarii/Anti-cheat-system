package com.anticheat.service;

import com.anticheat.model.Alert;
import com.anticheat.model.RiskReport;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Sends real-time alerts to the admin dashboard via WebSocket.
 *
 * Channels:
 *   /topic/alerts   — suspicious player alerts
 *   /topic/reports  — full risk reports
 *   /topic/stats    — aggregated system stats
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertService {

    private final SimpMessagingTemplate messagingTemplate;

    /**
     * Push a cheat detection alert to the admin dashboard.
     */
    public void sendAlert(RiskReport report) {
        Alert.AlertSeverity severity = switch (report.getRiskLevel()) {
            case CHEATER -> Alert.AlertSeverity.CRITICAL;
            case SUSPICIOUS -> Alert.AlertSeverity.WARNING;
            default -> Alert.AlertSeverity.INFO;
        };

        String message = buildAlertMessage(report);
        String details = buildAlertDetails(report);

        Alert alert = Alert.builder()
                .alertId(UUID.randomUUID().toString())
                .playerId(report.getPlayerId())
                .matchId(report.getMatchId())
                .severity(severity)
                .message(message)
                .details(details)
                .riskScore(report.getRiskScore())
                .shadowBanned(report.isShadowBanned())
                .acknowledged(false)
                .build();

        // Push to dashboard
        messagingTemplate.convertAndSend("/topic/alerts", alert);

        // Also push the full report for the player detail view
        messagingTemplate.convertAndSend("/topic/reports/" + report.getPlayerId(), report);

        log.info("📡 Alert sent for player {} — {} [score: {}]",
            report.getPlayerId(), severity, report.getRiskScore());
    }

    /**
     * Push a system-wide stats update (called periodically).
     */
    public void sendStatsUpdate(Object stats) {
        messagingTemplate.convertAndSend("/topic/stats", stats);
    }

    /**
     * Push a player state update.
     */
    public void sendPlayerUpdate(Object playerState) {
        messagingTemplate.convertAndSend("/topic/players", playerState);
    }

    // ─── Helpers ────────────────────────────────────────────────────────────

    private String buildAlertMessage(RiskReport report) {
        return switch (report.getRiskLevel()) {
            case CHEATER -> String.format("🚨 CHEATER DETECTED: Player %s (score: %.0f)",
                report.getPlayerId(), report.getRiskScore());
            case SUSPICIOUS -> String.format("⚠️ Suspicious activity: Player %s (score: %.0f)",
                report.getPlayerId(), report.getRiskScore());
            default -> String.format("ℹ️ Activity logged: Player %s", report.getPlayerId());
        };
    }

    private String buildAlertDetails(RiskReport report) {
        StringBuilder sb = new StringBuilder();
        sb.append("Primary: ").append(report.getPrimaryViolation());
        if (report.getViolations() != null && !report.getViolations().isEmpty()) {
            sb.append(" | Violations: ").append(report.getViolations().size());
        }
        if (report.isShadowBanned()) {
            sb.append(" | ⛔ AUTO SHADOW-BANNED");
        }
        return sb.toString();
    }
}

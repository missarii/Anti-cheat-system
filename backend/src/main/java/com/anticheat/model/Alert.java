package com.anticheat.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

/**
 * Alert message pushed to the admin dashboard via WebSocket.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Alert {

    private String alertId;
    private String playerId;
    private String matchId;
    private AlertSeverity severity;
    private String message;
    private String details;
    private double riskScore;
    private boolean shadowBanned;
    @Builder.Default
    private Instant timestamp = Instant.now();
    private boolean acknowledged;

    public enum AlertSeverity {
        INFO,
        WARNING,
        CRITICAL
    }
}

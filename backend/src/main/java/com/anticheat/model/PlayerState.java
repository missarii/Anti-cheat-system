package com.anticheat.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

/**
 * Real-time player state stored in Redis.
 * Tracks live session data and running statistics for cheat detection.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PlayerState implements Serializable {

    private String playerId;
    private String matchId;
    private String serverId;

    // Session info
    @Builder.Default
    private Instant sessionStart = Instant.now();
    @Builder.Default
    private Instant lastActivity = Instant.now();

    // Live position (for teleport detection)
    private Double lastPosX;
    private Double lastPosY;
    private Double lastPosZ;
    private Long lastPositionTimestamp;

    // Kill tracking
    @Builder.Default
    private Integer killsThisMinute = 0;
    @Builder.Default
    private Integer totalKills = 0;
    @Builder.Default
    private Integer headshotKills = 0;
    @Builder.Default
    private Integer totalShots = 0;

    // Speed / movement
    @Builder.Default
    private Double maxSpeedObserved = 0.0;
    @Builder.Default
    private Double avgSpeed = 0.0;

    // Input rate
    @Builder.Default
    private Integer maxApsObserved = 0;
    @Builder.Default
    private Double avgAps = 0.0;
    
    // OS & Process Telemetry
    @Builder.Default
    private Double avgCursorSpeed = 0.0;
    @Builder.Default
    private Double maxCursorSpeed = 0.0;
    private String lastActiveWindow;
    @Builder.Default
    private Integer blacklistedProcessFlags = 0;

    // Risk scoring
    @Builder.Default
    private Double riskScore = 0.0;
    @Builder.Default
    private PlayerStatus status = PlayerStatus.CLEAN;

    // Flag history
    @Builder.Default
    private Integer totalFlags = 0;
    @Builder.Default
    private String lastFlagReason = "";
    @Builder.Default
    private Instant lastFlaggedAt = null;

    // Shadow ban
    @Builder.Default
    private Boolean shadowBanned = false;

    public enum PlayerStatus {
        CLEAN,
        SUSPICIOUS,
        FLAGGED,
        BANNED
    }

    @com.fasterxml.jackson.annotation.JsonIgnore
    public double getHeadshotRatio() {
        if (totalKills == null || totalKills == 0) return 0.0;
        return headshotKills == null ? 0.0 : (double) headshotKills / totalKills;
    }
}

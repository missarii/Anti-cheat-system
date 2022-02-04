package com.anticheat.model;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

/**
 * Represents a single game event submitted by the game client.
 * Events include movement, kills, inputs, and other player actions.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class PlayerEvent {

    private String eventId;
    private String playerId;
    private String matchId;
    private String serverId;

    // Event classification
    private EventType eventType;

    // Movement data
    private Double posX;
    private Double posY;
    private Double posZ;
    private Double velocityX;
    private Double velocityY;
    private Double velocityZ;
    private Double speed;          // computed or reported

    // Combat data
    private String targetPlayerId;
    private Boolean isKill;
    private Boolean isHeadshot;
    private Double aimAngleX;
    private Double aimAngleY;
    private Double aimAngleDelta; // change in aim angle (ms)

    // Input data
    private Integer actionsPerSecond;
    private Long inputTimestamp;   // client-side timestamp (ms)

    // OS / Client Telemetry (Vanguard/BattlEye style)
    private List<String> openProcesses;
    private Double cursorSpeedX;
    private Double cursorSpeedY;
    private String activeWindow;
    private Boolean isVirtualMachine;

    // Server metadata
    private Long serverTimestamp;
    @Builder.Default
    private Instant receivedAt = Instant.now();

    public enum EventType {
        MOVEMENT,
        SHOOT,
        KILL,
        HIT,
        RESPAWN,
        INPUT_BURST,
        TELEPORT_DETECTED,
        CONNECT,
        DISCONNECT
    }
}

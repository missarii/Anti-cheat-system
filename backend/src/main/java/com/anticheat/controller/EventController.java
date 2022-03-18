package com.anticheat.controller;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.RiskReport;
import com.anticheat.service.DetectionEngine;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

/**
 * REST API for receiving game events from game servers / game clients.
 *
 * Endpoints:
 *   POST /api/events           — single event
 *   POST /api/events/batch     — bulk event ingestion (up to 100)
 *   POST /api/events/simulate  — simulate random events (for testing)
 */
@Slf4j
@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
public class EventController {

    private final DetectionEngine detectionEngine;

    /**
     * Accept a single game event.
     */
    @PostMapping
    public ResponseEntity<Map<String, Object>> receiveEvent(@RequestBody PlayerEvent event) {
        // Assign event ID if missing
        if (event.getEventId() == null) {
            event.setEventId(UUID.randomUUID().toString());
        }
        if (event.getServerTimestamp() == null) {
            event.setServerTimestamp(System.currentTimeMillis());
        }

        log.debug("Received event {} from player {}", event.getEventId(), event.getPlayerId());

        // Fire and forget (async)
        detectionEngine.processEvent(event);

        return ResponseEntity.accepted().body(Map.of(
            "status", "accepted",
            "eventId", event.getEventId(),
            "message", "Event submitted for analysis"
        ));
    }

    /**
     * Accept a batch of events (up to 100).
     */
    @PostMapping("/batch")
    public ResponseEntity<Map<String, Object>> receiveBatch(@RequestBody List<PlayerEvent> events) {
        if (events == null || events.isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("error", "Empty batch"));
        }
        if (events.size() > 100) {
            return ResponseEntity.badRequest().body(Map.of("error", "Batch size exceeds 100"));
        }

        long startTime = System.currentTimeMillis();
        List<String> eventIds = new ArrayList<>();

        for (PlayerEvent event : events) {
            if (event.getEventId() == null) event.setEventId(UUID.randomUUID().toString());
            if (event.getServerTimestamp() == null) event.setServerTimestamp(System.currentTimeMillis());
            eventIds.add(event.getEventId());
            detectionEngine.processEvent(event);
        }

        log.info("Batch of {} events queued in {}ms", events.size(), System.currentTimeMillis() - startTime);

        return ResponseEntity.accepted().body(Map.of(
            "status", "accepted",
            "count", events.size(),
            "eventIds", eventIds
        ));
    }

    /**
     * Simulate random player events for demo/testing purposes.
     * Generates events with varying cheat patterns.
     */
    @PostMapping("/simulate")
    public ResponseEntity<Map<String, Object>> simulate(
            @RequestParam(defaultValue = "10") int count,
            @RequestParam(defaultValue = "false") boolean includeCheaters) {

        List<String> playerIds = List.of(
            "player-001", "player-002", "player-003", "player-cheater-001",
            "player-cheater-002", "player-004", "player-005", "player-suspicious-001"
        );
        String matchId = "match-" + System.currentTimeMillis();
        Random random = new Random();
        List<PlayerEvent> events = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            String playerId = playerIds.get(random.nextInt(playerIds.size()));
            boolean isCheater = includeCheaters && playerId.contains("cheater");
            boolean isSuspicious = playerId.contains("suspicious");

            PlayerEvent event = buildSimulatedEvent(playerId, matchId, isCheater, isSuspicious, random);
            events.add(event);
            detectionEngine.processEvent(event);
        }

        return ResponseEntity.accepted().body(Map.of(
            "status", "simulated",
            "count", count,
            "matchId", matchId,
            "includedCheaters", includeCheaters
        ));
    }

    // ─── Simulation helper ──────────────────────────────────────────────────

    private PlayerEvent buildSimulatedEvent(String playerId, String matchId,
                                             boolean isCheater, boolean isSuspicious, Random random) {
        PlayerEvent.EventType[] types = PlayerEvent.EventType.values();
        PlayerEvent.EventType type = types[random.nextInt(types.length - 2)]; // avoid CONNECT/DISCONNECT

        PlayerEvent.PlayerEventBuilder builder = PlayerEvent.builder()
                .eventId(UUID.randomUUID().toString())
                .playerId(playerId)
                .matchId(matchId)
                .serverId("server-eu-1")
                .eventType(type)
                .serverTimestamp(System.currentTimeMillis());

        if (isCheater) {
            // Speed hack + aimbot + macro + OS cheats
            builder.speed(random.nextDouble() * 50 + 30)                    // 30-80 (limit=20)
                   .actionsPerSecond(random.nextInt(15) + 25)               // 25-40 (limit=20)
                   .posX(random.nextDouble() * 1000)
                   .posY(random.nextDouble() * 1000)
                   .posZ(random.nextDouble() * 50)
                   .isKill(random.nextDouble() > 0.4)
                   .isHeadshot(random.nextDouble() > 0.05)                  // 95%+ headshots
                   .aimAngleDelta(random.nextDouble() * 80 + 60)           // snap angles
                   .openProcesses(List.of("CheatEngine.exe", "Discord.exe"))
                   .cursorSpeedX(random.nextDouble() * 60 + 40)
                   .cursorSpeedY(random.nextDouble() * 60 + 40)
                   .activeWindow("Counter-Strike");

        } else if (isSuspicious) {
            // Borderline suspicious
            builder.speed(random.nextDouble() * 10 + 18)                    // 18-28
                   .actionsPerSecond(random.nextInt(8) + 16)               // 16-24
                   .posX(random.nextDouble() * 1000)
                   .posY(random.nextDouble() * 1000)
                   .posZ(random.nextDouble() * 50)
                   .isKill(random.nextDouble() > 0.6)
                   .isHeadshot(random.nextDouble() > 0.3)
                   .aimAngleDelta(random.nextDouble() * 30 + 20)
                   .openProcesses(List.of("Chrome.exe", "OBS.exe"))
                   .cursorSpeedX(random.nextDouble() * 40 + 10)
                   .cursorSpeedY(random.nextDouble() * 40 + 10)
                   .activeWindow("Counter-Strike");

        } else {
            // Normal player
            builder.speed(random.nextDouble() * 15 + 1)                     // 1-16
                   .actionsPerSecond(random.nextInt(10) + 1)               // 1-11
                   .posX(random.nextDouble() * 1000)
                   .posY(random.nextDouble() * 1000)
                   .posZ(random.nextDouble() * 50)
                   .isKill(random.nextDouble() > 0.85)
                   .isHeadshot(random.nextDouble() > 0.7)
                   .aimAngleDelta(random.nextDouble() * 20)
                   .openProcesses(List.of("Spotify.exe", "Steam.exe"))
                   .cursorSpeedX(random.nextDouble() * 20 + 5)
                   .cursorSpeedY(random.nextDouble() * 20 + 5)
                   .activeWindow("Counter-Strike");
        }

        return builder.build();
    }
}

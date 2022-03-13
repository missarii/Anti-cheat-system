package com.anticheat.engine;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.PlayerState;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Detects OS-level anomalies:
 * 1. Blacklisted processes running in the background.
 * 2. Unnatural cursor speeds indicating macro/botting.
 * 3. VM detection.
 */
@Slf4j
@Component
public class ProcessAnalyzer {

    // Common cheat engines or macro tools
    private static final Set<String> BLACKLISTED_PROCESSES = Set.of(
            "cheatengine.exe", "autohotkey.exe", "aimbot.exe",
            "xigncode_bypass.exe", "memoryhacker.exe", "injector.exe"
    );

    // Max reasonable cursor speed (pixels per ms)
    private static final double MAX_CURSOR_SPEED = 50.0;

    public List<String> analyze(PlayerEvent event, PlayerState state) {
        List<String> violations = new ArrayList<>();

        // 1. Process blacklist check
        if (event.getOpenProcesses() != null) {
            for (String process : event.getOpenProcesses()) {
                if (BLACKLISTED_PROCESSES.contains(process.toLowerCase())) {
                    violations.add(String.format("BLACKLISTED_PROCESS: %s", process));
                    log.warn("🚨 Blacklisted process detected for player {} — {}", event.getPlayerId(), process);
                }
            }
        }

        // 2. Cursor speed check
        if (event.getCursorSpeedX() != null && event.getCursorSpeedY() != null) {
            double totalSpeed = Math.sqrt(
                Math.pow(event.getCursorSpeedX(), 2) + Math.pow(event.getCursorSpeedY(), 2)
            );
            
            if (totalSpeed > MAX_CURSOR_SPEED) {
                violations.add(String.format("UNNATURAL_CURSOR_SPEED: %.1f px/ms", totalSpeed));
                log.warn("🚨 Unnatural cursor speed for player {} — {:.1f} px/ms", event.getPlayerId(), totalSpeed);
            }
        }

        // 3. VM detection
        if (Boolean.TRUE.equals(event.getIsVirtualMachine())) {
            violations.add("VIRTUAL_MACHINE_DETECTED");
        }

        return violations;
    }

    public double calculateRiskDelta(PlayerEvent event, PlayerState state) {
        double delta = 0.0;

        if (event.getOpenProcesses() != null) {
            for (String process : event.getOpenProcesses()) {
                if (BLACKLISTED_PROCESSES.contains(process.toLowerCase())) {
                    // Massive penalty for blacklisted process
                    delta += 100.0; 
                }
            }
        }

        if (event.getCursorSpeedX() != null && event.getCursorSpeedY() != null) {
            double totalSpeed = Math.sqrt(
                Math.pow(event.getCursorSpeedX(), 2) + Math.pow(event.getCursorSpeedY(), 2)
            );
            if (totalSpeed > MAX_CURSOR_SPEED) {
                delta += Math.min(40.0, (totalSpeed - MAX_CURSOR_SPEED) * 2.0);
            }
        }

        if (Boolean.TRUE.equals(event.getIsVirtualMachine())) {
            delta += 20.0;
        }

        return delta;
    }
}

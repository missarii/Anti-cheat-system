package com.anticheat;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableAsync
@EnableScheduling
public class AntiCheatApplication {

    public static void main(String[] args) {
        SpringApplication.run(AntiCheatApplication.class, args);
        System.out.println("""
                ╔══════════════════════════════════════════════════╗
                ║   🎮 Anti-Cheat Detection System - ONLINE 🎮    ║
                ║   Backend running on http://localhost:8080       ║
                ║   WebSocket ready for live dashboard updates     ║
                ╚══════════════════════════════════════════════════╝
                """);
    }
}

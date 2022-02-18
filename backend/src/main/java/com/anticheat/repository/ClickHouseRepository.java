package com.anticheat.repository;

import com.anticheat.model.PlayerEvent;
import com.anticheat.model.RiskReport;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import jakarta.annotation.PostConstruct;
import java.sql.*;
import java.util.*;

/**
 * ClickHouse repository for analytics storage.
 *
 * Tables:
 *   anticheat.risk_reports  — all detection reports
 *   anticheat.player_events — all game events for replay analysis
 *
 * Uses JDBC directly for maximum control over ClickHouse-specific SQL.
 */
@Slf4j
@Repository
public class ClickHouseRepository {

    @Value("${clickhouse.url:jdbc:clickhouse://localhost:8123/anticheat}")
    private String clickhouseUrl;

    @Value("${clickhouse.username:default}")
    private String username;

    @Value("${clickhouse.password:}")
    private String password;

    private boolean available = false;

    @PostConstruct
    public void initialize() {
        try {
            // Test connection and create tables
            try (Connection conn = getConnection()) {
                createTables(conn);
                available = true;
                log.info("✅ ClickHouse connected and tables ready");
            }
        } catch (Exception e) {
            log.warn("⚠️  ClickHouse not available ({}). Reports will be logged only. " +
                     "Start ClickHouse container to enable analytics.", e.getMessage());
            available = false;
        }
    }

    /**
     * Save a risk report to ClickHouse.
     */
    public void saveReport(RiskReport report) {
        if (!available) {
            log.debug("ClickHouse unavailable — skipping report persist for {}", report.getPlayerId());
            return;
        }

        String sql = """
            INSERT INTO anticheat.risk_reports
            (report_id, player_id, match_id, trigger_event_id, risk_score, risk_level,
             primary_violation, violations_count, observed_speed, observed_aps,
             headshot_ratio, kills_per_minute, action_taken, shadow_banned, detected_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, report.getReportId());
            ps.setString(2, report.getPlayerId());
            ps.setString(3, report.getMatchId() != null ? report.getMatchId() : "");
            ps.setString(4, report.getTriggerEventId() != null ? report.getTriggerEventId() : "");
            ps.setDouble(5, report.getRiskScore());
            ps.setString(6, report.getRiskLevel().name());
            ps.setString(7, report.getPrimaryViolation());
            ps.setInt(8, report.getViolations() != null ? report.getViolations().size() : 0);
            ps.setDouble(9, report.getObservedSpeed() != null ? report.getObservedSpeed() : 0.0);
            ps.setInt(10, report.getObservedAps() != null ? report.getObservedAps() : 0);
            ps.setDouble(11, report.getHeadshotRatio() != null ? report.getHeadshotRatio() : 0.0);
            ps.setInt(12, report.getKillsPerMinute() != null ? report.getKillsPerMinute() : 0);
            ps.setString(13, report.getActionTaken().name());
            ps.setBoolean(14, report.isShadowBanned());
            ps.setTimestamp(15, Timestamp.from(report.getDetectedAt()));
            ps.executeUpdate();

        } catch (Exception e) {
            log.error("Failed to save report to ClickHouse: {}", e.getMessage());
        }
    }

    /**
     * Save a raw event for replay analysis.
     */
    public void saveEvent(PlayerEvent event) {
        if (!available) return;

        String sql = """
            INSERT INTO anticheat.player_events
            (event_id, player_id, match_id, event_type, speed, actions_per_second,
             pos_x, pos_y, pos_z, is_kill, is_headshot, aim_angle_delta, received_at)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, event.getEventId() != null ? event.getEventId() : UUID.randomUUID().toString());
            ps.setString(2, event.getPlayerId());
            ps.setString(3, event.getMatchId() != null ? event.getMatchId() : "");
            ps.setString(4, event.getEventType() != null ? event.getEventType().name() : "UNKNOWN");
            ps.setDouble(5, event.getSpeed() != null ? event.getSpeed() : 0.0);
            ps.setInt(6, event.getActionsPerSecond() != null ? event.getActionsPerSecond() : 0);
            ps.setDouble(7, event.getPosX() != null ? event.getPosX() : 0.0);
            ps.setDouble(8, event.getPosY() != null ? event.getPosY() : 0.0);
            ps.setDouble(9, event.getPosZ() != null ? event.getPosZ() : 0.0);
            ps.setBoolean(10, Boolean.TRUE.equals(event.getIsKill()));
            ps.setBoolean(11, Boolean.TRUE.equals(event.getIsHeadshot()));
            ps.setDouble(12, event.getAimAngleDelta() != null ? event.getAimAngleDelta() : 0.0);
            ps.setTimestamp(13, Timestamp.from(event.getReceivedAt()));
            ps.executeUpdate();

        } catch (Exception e) {
            log.error("Failed to save event to ClickHouse: {}", e.getMessage());
        }
    }

    /**
     * Get player report history from ClickHouse.
     */
    public List<Map<String, Object>> getPlayerReportHistory(String playerId) {
        if (!available) return getFallbackHistory(playerId);

        String sql = """
            SELECT report_id, risk_score, risk_level, primary_violation,
                   violations_count, action_taken, shadow_banned, detected_at
            FROM anticheat.risk_reports
            WHERE player_id = ?
            ORDER BY detected_at DESC
            LIMIT 100
            """;

        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, playerId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("reportId", rs.getString("report_id"));
                row.put("riskScore", rs.getDouble("risk_score"));
                row.put("riskLevel", rs.getString("risk_level"));
                row.put("primaryViolation", rs.getString("primary_violation"));
                row.put("violationsCount", rs.getInt("violations_count"));
                row.put("actionTaken", rs.getString("action_taken"));
                row.put("shadowBanned", rs.getBoolean("shadow_banned"));
                row.put("detectedAt", rs.getTimestamp("detected_at"));
                results.add(row);
            }
        } catch (Exception e) {
            log.error("Failed to query player history: {}", e.getMessage());
        }
        return results;
    }

    /**
     * Get most recent reports across all players.
     */
    public List<Map<String, Object>> getRecentReports(int limit) {
        if (!available) return new ArrayList<>();

        String sql = """
            SELECT player_id, match_id, risk_score, risk_level, primary_violation,
                   action_taken, shadow_banned, detected_at
            FROM anticheat.risk_reports
            ORDER BY detected_at DESC
            LIMIT ?
            """;

        List<Map<String, Object>> results = new ArrayList<>();
        try (Connection conn = getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setInt(1, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("playerId", rs.getString("player_id"));
                row.put("matchId", rs.getString("match_id"));
                row.put("riskScore", rs.getDouble("risk_score"));
                row.put("riskLevel", rs.getString("risk_level"));
                row.put("primaryViolation", rs.getString("primary_violation"));
                row.put("actionTaken", rs.getString("action_taken"));
                row.put("shadowBanned", rs.getBoolean("shadow_banned"));
                row.put("detectedAt", rs.getTimestamp("detected_at"));
                results.add(row);
            }
        } catch (Exception e) {
            log.error("Failed to query recent reports: {}", e.getMessage());
        }
        return results;
    }

    /**
     * Get violation distribution for heatmap.
     */
    public Map<String, Object> getViolationDistribution() {
        if (!available) return Map.of("data", List.of());

        String sql = """
            SELECT primary_violation, count() as cnt,
                   avg(risk_score) as avg_score
            FROM anticheat.risk_reports
            WHERE detected_at >= now() - INTERVAL 24 HOUR
            GROUP BY primary_violation
            ORDER BY cnt DESC
            """;

        List<Map<String, Object>> distribution = new ArrayList<>();
        try (Connection conn = getConnection();
             Statement stmt = conn.createStatement();
             ResultSet rs = stmt.executeQuery(sql)) {
            while (rs.next()) {
                Map<String, Object> row = new HashMap<>();
                row.put("violation", rs.getString("primary_violation"));
                row.put("count", rs.getLong("cnt"));
                row.put("avgScore", rs.getDouble("avg_score"));
                distribution.add(row);
            }
        } catch (Exception e) {
            log.error("Failed to query violation distribution: {}", e.getMessage());
        }
        return Map.of("data", distribution, "window", "24h");
    }

    // ─── Private helpers ────────────────────────────────────────────────────

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(clickhouseUrl, username, password);
    }

    private void createTables(Connection conn) throws SQLException {
        // Database
        conn.createStatement().execute("CREATE DATABASE IF NOT EXISTS anticheat");

        // Risk reports table
        conn.createStatement().execute("""
            CREATE TABLE IF NOT EXISTS anticheat.risk_reports (
                report_id       String,
                player_id       String,
                match_id        String,
                trigger_event_id String,
                risk_score      Float64,
                risk_level      String,
                primary_violation String,
                violations_count Int32,
                observed_speed  Float64,
                observed_aps    Int32,
                headshot_ratio  Float64,
                kills_per_minute Int32,
                action_taken    String,
                shadow_banned   Bool,
                detected_at     DateTime
            ) ENGINE = MergeTree()
            ORDER BY (player_id, detected_at)
            PARTITION BY toYYYYMM(detected_at)
            """);

        // Player events table
        conn.createStatement().execute("""
            CREATE TABLE IF NOT EXISTS anticheat.player_events (
                event_id        String,
                player_id       String,
                match_id        String,
                event_type      String,
                speed           Float64,
                actions_per_second Int32,
                pos_x           Float64,
                pos_y           Float64,
                pos_z           Float64,
                is_kill         Bool,
                is_headshot     Bool,
                aim_angle_delta Float64,
                received_at     DateTime
            ) ENGINE = MergeTree()
            ORDER BY (player_id, received_at)
            PARTITION BY toYYYYMM(received_at)
            """);

        log.info("ClickHouse tables created/verified");
    }

    /**
     * Fallback data when ClickHouse is not available.
     */
    private List<Map<String, Object>> getFallbackHistory(String playerId) {
        return new ArrayList<>();
    }
}

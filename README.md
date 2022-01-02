# 🎮 Vanguard Secure — Real-Time Anti-Cheat System

An industry-level, highly concurrent real-time anti-cheat detection engine designed for modern gaming backends.

Built to mimic the architecture of production systems used by major studios, this project features a high-throughput Java backend, Redis for low-latency state tracking, ClickHouse for behavioral analytics, and a React-based WebSocket dashboard.

---

## 🌟 Features

*   **Real-time Threat Detection:** Instantly evaluates player telemetry (movement, combat, inputs) to detect anomalies like speed hacks, teleportation, aimbots, and macro usage.
*   **Dynamic Risk Scoring:** Players are assigned a risk score that decays over time for clean behavior but spikes rapidly upon detecting suspicious actions.
*   **Automated Actions:** Configurable thresholds for auto-flagging and auto-shadow-banning players exhibiting blatant cheat behaviors.
*   **OS-Level Telemetry Detection:** Analyzes running processes, active windows, and cursor patterns to detect blacklisted tools (e.g., CheatEngine) and unnatural, robotic cursor speeds indicative of macro-bots.
*   **Live Operations Dashboard:** A stunning, dark-themed React dashboard displaying live system KPIs, animated alert feeds, risk distribution charts, and a priority target list.
*   **Live Simulation Mode:** A built-in simulator to generate realistic game telemetry, including both normal and cheating players, to demonstrate the detection engine's capabilities in real-time.
*   **High Performance Data Pipeline:** Asynchronous, multithreaded processing utilizing Redis for hot state and ClickHouse for cold storage analytics.

## ⚙️ Functionalities

*   **Movement Analysis:** Computes velocity from position deltas to catch speed modifications and impossible jumps (teleportation).
*   **Combat Analysis:** Monitors kill rates and headshot ratios to identify potential aimbot users. Tracks sudden, unnatural aim angle snaps.
*   **Input & OS Analysis:** Calculates Actions Per Second (APS) and aggregates cursor speeds (px/ms) to detect macro bots. Cross-references active applications and background processes against a blacklist (e.g., memory injectors, AutoHotKey).
*   **Manual Admin Controls:** Dashboard allows admins to manually apply or lift shadow-bans on suspected players.
*   **Historical Analytics:** All risk reports and game events are persisted to ClickHouse, enabling future queries for cheat heatmaps and behavior trends.

---

## 🛠️ Used Technologies

**Backend:**
*   Java 17 & Spring Boot 3
*   Multithreading (ThreadPoolTaskExecutor)
*   WebSockets (STOMP protocol)
*   Spring Data Redis & Lettuce Client
*   ClickHouse JDBC

**Frontend:**
*   React 18 & Vite
*   Framer Motion (Animations)
*   Recharts (Data Visualization)
*   Axios & SockJS

**Infrastructure:**
*   Docker & Docker Compose

---

## 🗄️ Database Architecture: Redis & ClickHouse

This system employs a dual-database architecture, heavily used in real-time gaming environments to separate latency-sensitive operations from heavy analytical workloads.

### 1. The "Hot State" — Redis
Redis acts as the ultra-fast, in-memory datastore for active game sessions.
*   **Purpose:** Millisecond-latency read/writes during event evaluation.
*   **Data Stored:** Live `PlayerState` (current position, running averages for speed and APS, rolling kill counters).
*   **Design:** Uses TTLs (Time-To-Live) to automatically expire inactive player sessions and rolling window counters (e.g., kills in the last 60 seconds).

### 2. The "Cold Storage" / Analytics — ClickHouse
ClickHouse is a column-oriented database management system (DBMS) designed for online analytical processing (OLAP).
*   **Purpose:** High-throughput ingestion and lightning-fast aggregation queries over massive datasets.
*   **Data Stored:** `risk_reports` (detected violations and scores) and `player_events` (raw telemetry for replays).
*   **Design:** Utilizes `MergeTree` engines partitioned by month (`toYYYYMM`). This allows the system to ingest thousands of events per second without slowing down, while simultaneously serving complex aggregation queries (like violation heatmaps) to the admin dashboard instantly.

---

## 📐 System Architecture Design

```text
[ Game Clients / Servers ]
          │
          ▼ (REST / JSON Telemetry)
[ EventController (Spring Boot) ] ──► (Simulation Engine)
          │
          ▼ (Async Thread Pool)
[ DetectionEngine (Pipeline) ]
          │
          ├──► 1. Fetch/Update Hot State ──► [ REDIS ]
          │
          ├──► 2. Evaluate Rules
          │       ├─► MovementAnalyzer
          │       ├─► AimAnalyzer
          │       ├─► ActionRateAnalyzer
          │       └─► ProcessAnalyzer (OS Telemetry)
          │
          ├──► 3. Generate RiskReport & Update Score ──► [ REDIS ]
          │
          ├──► 4. Persist Telemetry & Reports ──► [ CLICKHOUSE ]
          │
          └──► 5. Broadcast Alerts
                  │
                  ▼ (STOMP WebSockets)
[ React Admin Dashboard ]
```

---

## 🚀 Quick Start

Requirements: Docker and Docker Compose.

```bash
# 1. Start the entire stack (Redis, ClickHouse, Backend, Frontend)
docker-compose up -d --build

# 2. Access the Admin Dashboard
open http://localhost:3000

# 3. View the Backend API/Health
open http://localhost:8080/api/admin/health
```

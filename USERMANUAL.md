# 📖 Vanguard Secure — User Manual

Welcome to the Vanguard Secure Anti-Cheat Operations Center. This guide will explain how to operate the real-time dashboard and understand the data presented.

## 1. Launching the System

Ensure Docker is installed on your machine.
Open your terminal, navigate to the project directory, and run:
`docker-compose up -d --build`

Wait roughly 30-60 seconds for the databases and Java backend to fully initialize.
Open your browser and navigate to: `http://localhost:3000`

## 2. Navigating the Dashboard

The dashboard is designed for high-visibility monitoring of live game telemetry.

### The Header & Simulation
In the top right corner, you will find the **"Run Live Simulation"** button.
*   **Action:** Clicking this injects a burst of synthetic game telemetry into the backend.
*   **Result:** You will immediately see the system spring to life. It simulates a mix of normal players and blatant cheaters (speed hacks, aimbots).

### KPI Cards (Top Row)
*   **Active Players:** Total number of unique players currently tracked in Redis.
*   **Clean Status:** Players with a risk score near zero.
*   **Suspicious Activity:** Players whose score has crossed the threshold (e.g., 35+). They are not banned yet, but are being closely monitored.
*   **Critical Detections:** Players whose score has exceeded the critical threshold (e.g., 70+).

### Live Threat Feed (Left Column)
This scrolling feed displays real-time alerts pushed directly from the backend via WebSockets.
*   **Yellow Alerts:** Suspicious behavior detected (e.g., borderline high APS or sudden movement).
*   **Red Alerts:** Critical violations. The player has triggered a severe rule, such as an impossible speed hack, blatant aimbot snap, or a blacklisted background process like CheatEngine was detected.

### System Threat Level Chart
A visual representation of the overall health of your active player base. A healthy game should be overwhelmingly green.

### Priority Target List (Right Column)
This is the actionable list for administrators. It ranks the top tracked suspects.
*   **Risk Score:** The dynamically calculated danger level.
*   **Violations:** A summary of why they are on the list (e.g., "SPEED_HACK", "BLACKLISTED_PROCESS").
*   **Active Window:** Shows what application the user is actively focused on (should be the game).
*   **Avg Cursor Speed:** Tracks the average pixels-per-millisecond of their mouse. Unnaturally high numbers indicate robotic macro usage.
*   **Actions:** 
    *   **Ban:** Instantly applies a shadow-ban flag to the player's session.
    *   **Unban:** Clears the player's risk score and lifts the ban.

## 3. Understanding the Detection Engine

The system does not usually ban immediately on a single minor infraction. It uses an **additive, decaying risk score**.
*   **Scoring:** Every violation adds points to the player's risk score. Extreme violations (like moving at 5x the maximum speed) add massive points instantly.
*   **Decay:** Over time, if a player behaves normally, their score slowly decays. This prevents false positives from lag spikes accumulating over an hour.
*   **Auto-Ban:** If a score crosses the ultimate threshold (e.g., 80+), the system will automatically flag the player as `SHADOW_BANNED`.

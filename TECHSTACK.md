# Technology Stack Details

## ☕ Backend Technologies

### 1. Java 17 & Spring Boot 3
The core foundation of the backend. Chosen for its robust enterprise-grade capabilities, excellent multithreading support, and mature ecosystem. Spring Boot handles dependency injection, REST API creation, and configuration management seamlessly.

### 2. Spring WebSockets (STOMP)
Used for real-time bidirectional communication between the server and the admin dashboard. STOMP (Simple Text Oriented Messaging Protocol) provides a structured format for messages over WebSockets, allowing topic-based publish/subscribe mechanisms (e.g., subscribing to `/topic/alerts`).

### 3. Java Concurrency (ExecutorService / @Async)
High-throughput event processing is achieved using Spring's `@Async` running on a dedicated `ThreadPoolTaskExecutor`. This prevents the REST controllers from blocking while the detection engine evaluates complex rules (like OS telemetry checking, aimbot detection).

### 4. OS-Level Telemetry Processing
The backend is designed to receive and process deep client-side telemetry arrays simulating data from anti-cheat clients (like Vanguard). This includes parsing open process lists and validating active windows to combat injectors and overlays.

### 4. Spring Data Redis & Lettuce
Lettuce is a scalable, thread-safe Redis client. We use it to interact with Redis for sub-millisecond read/writes of player states, tracking rolling averages, and managing session TTLs.

### 5. ClickHouse JDBC
The official JDBC driver is used to execute native, high-performance inserts and aggregations against ClickHouse, bypassing ORM overhead for maximum ingestion speed.

## ⚛️ Frontend Technologies

### 1. React 18 & Vite
React is used for building a declarative, component-based UI. Vite is the modern build tool of choice, providing instantaneous hot-module replacement (HMR) during development and highly optimized static bundles for production.

### 2. Framer Motion
A production-ready motion library for React. Used to power the smooth slide-in animations of the live alert feed, adding to the "premium" feel of the dashboard.

### 3. Recharts
A composable charting library built on React components. Used to render the dynamic Risk Distribution Pie Chart.

### 4. Tailwind-inspired Vanilla CSS (Glassmorphism)
While avoiding heavy utility frameworks unless requested, the custom CSS implements a design system mirroring modern UI trends: CSS variables for theming, flex/grid layouts, and glassmorphism (translucency + background blur).

### 5. Axios & SockJS
Axios handles standard HTTP REST requests for fetching historical stats and triggering simulations. SockJS provides a WebSocket fallback mechanism ensuring the STOMP client can connect even in restrictive network environments.

## 🐳 Infrastructure Layer

### 1. Docker
Containerizes the applications ensuring environment consistency. We use multi-stage builds to compile the Java and React apps and serve only the lean runtime artifacts.

### 2. Docker Compose
Orchestrates the entire stack: spinning up the Redis and ClickHouse databases alongside the backend and frontend containers, establishing isolated network communication between them.

# Krikbuzz Live (Spring Boot + MySQL) — Architecture Overview

## Layered Package Structure
- `com.krikbuzz.config` — `SecurityConfig`, `WebSocketConfig`, `AsyncConfig`, `DataSeeder`
- `com.krikbuzz.controller` — `HealthController`, `AuthController`, `MatchController`, `AdminController`
- `com.krikbuzz.service` — `AuthService`, `MatchService`, `PredictionService`, `ChatService`, `ChatRateLimiter`, `AskMatchService`, `AsyncAiService`, `GeminiService`
- `com.krikbuzz.scoring` — `CricketScoringEngine` (scoring rules + derived scorecard + Match Pulse)
- `com.krikbuzz.simulator` — `BallSimulatorService` (`@Scheduled` demo match driver)
- `com.krikbuzz.websocket` — `MatchWebSocketHandler` (native `/ws` hub with race-safe high-water-mark replay)
- `com.krikbuzz.security` — `JwtService`, `JwtAuthenticationFilter`, `AuthenticatedUser`
- `com.krikbuzz.model` & `com.krikbuzz.repository` — 10 MySQL 8 InnoDB JPA entities & Spring Data repositories

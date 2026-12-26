# Krikbuzz Live — Phase 1 + Phase 2 Complete Backend (Java + Spring Boot + MySQL)

Complete production-grade backend for **Krikbuzz Live** built with **Java 17, Spring Boot 3.3.5, Spring Security + JWT, MySQL 8, Spring Data JPA, Flyway Migrations, Native WebSockets (`/ws`), and Google Gemini AI**.

## Completed Features

### Phase 1 — Foundation & Real-Time Engine
- **Auth & Roles (M1):** `POST /api/auth/signup` (server-enforced `FAN`), `POST /api/auth/login`, `GET /api/auth/me`, BCrypt hashing, JJWT Bearer tokens, and `ADMIN`-only protection on `POST /api/matches/{id}/simulate` & `/api/admin/**`.
- **MySQL 8 + Flyway Schema (M2):** 10 InnoDB tables (`V1__init_schema.sql`) plus safe, idempotent IND vs AUS migration (`V2__configure_demo_match_ind_vs_aus.sql`).
- **Cricket Scoring Engine (`CricketScoringEngine.java`):** Accurate legal balls vs `seq`, wides/no-balls/byes/leg-byes, overs, run rate, required run rate, scorecard derivation, and **Match Pulse** momentum telemetry.
- **Always-Live `demo` Simulator (`BallSimulatorService.java`):** Auto-runs every 2.5s via `@Scheduled`, commits atomically before broadcasting, and rolls over innings/cycles without erasing history or predictions.
- **Native WebSocket Hub (`MatchWebSocketHandler.java`) (M3):** `/ws?matchId=<id>&since=<seq>` with race-safe high-water-mark buffered reconnect replay.

### Phase 2 — Predictions, Fan Chat & Gemini AI
- **Predictions & Live Leaderboard (M4):** `POST /api/matches/{id}/predictions` (`0-5`, `6-10`, `11+`), server-side over locking (`400`), duplicate prevention (`409`), automatic over-end scoring (`10` exact / `3` adjacent / `0` opposite), `GET /api/matches/{id}/predictions/me`, and real-time `GET /api/matches/{id}/leaderboard` + WebSocket `"type": "leaderboard"` push.
- **Fan Chat with Rate Limit & AI Moderation (M5):** `POST /api/matches/{id}/chat` + `GET /api/matches/{id}/chat`, sliding-window rate limit (**5 messages / 10 seconds** → HTTP `429` + `Retry-After`), deterministic guardrail + Gemini contextual moderation blocking abuse with **HTTP `422`**, and real-time WebSocket `"type": "chat"` broadcast.
- **Async Non-Blocking AI Commentary (M6a):** Dedicated `@Async("aiTaskExecutor")` worker (`AsyncAiService.java`) generates 1-line ball-grounded commentary via Gemini (`gemini-3.5-flash-lite`, configurable via `GEMINI_MODEL`, with safe fallback), persists to `commentaries` + `balls.commentary_text`, and pushes `"type": "commentary"` over `/ws` without ever delaying the live score.
- **Database-Grounded "Ask the Match" (M6b):** `POST /api/matches/{id}/ask` extracts a verified MySQL `MatchFactSheet` (`AskMatchService.java`), rejects prompt injections and out-of-scope queries without fabricating stats, and answers strictly from stored match data via Gemini (or deterministic fallback).
- **AI Innings Summary (G2):** Generates a 1-sentence innings recap + 3 strictly data-grounded highlights on innings completion and pushes `"type": "innings_summary"` over `/ws`.
- **Admin Overview API:** `GET /api/admin/overview` (ADMIN-only) for Phase 3 Admin Dashboard integration.

## Quick Start

### 1. Run All 11 Automated Test Suites (Zero External DB Setup Required)
```bash
mvn test
```

### 2. Start MySQL 8 & Run Live Server
```bash
docker compose up -d mysql
cp .env.example .env
# Optional: set GEMINI_API_KEY in your environment for live Gemini responses
mvn spring-boot:run
```
- Health: `GET http://localhost:4000/api/health` → `{"status":"ok"}`
- WebSocket: `ws://localhost:4000/ws?matchId=demo&since=0`

## Documentation
- [API Reference](docs/API.md)
- [Race-Safe WebSocket Replay](docs/WEBSOCKET_REPLAY.md)
- [Architecture Overview](docs/ARCHITECTURE.md)
- [20-Minute Technical Walkthrough Q&A](docs/WALKTHROUGH.md)

# Krikbuzz Live — Full-Stack Real-Time Cricket Match Centre

**Tagline:** *"Every Ball. Every Fan. Every Moment."*

Complete full-stack monorepo combining:
- **`backend/`** — Java 17, Spring Boot 3.3.5, Spring Security + JWT, MySQL 8 + Flyway, Native WebSockets (`/ws`), Cricket Scoring Engine, Always-Live `demo` Simulator, Over Predictions, Rate-Limited + AI-Moderated Chat, Async Gemini Commentary, Grounded "Ask the Match", and 10 JUnit 5 test suites.
- **`frontend/`** — React 18, TypeScript, Vite, Tailwind CSS dark stadium UI, **Match Pulse** signature momentum telemetry, Live Match Centre (6 tabs), Predictions, Real-Time Fan Chat, Voice-enabled Ask the Match, Admin Control Room, Wicket Browser Push Alerts, and Offline PWA Scorecard caching.

## Quick Start (Local Development)

### Option A — One-Command Full Stack via Docker Compose
```bash
cp .env.example .env
# Optional: set GEMINI_API_KEY in .env
docker compose up --build
```
- Frontend: `http://localhost:5173`
- Backend API: `http://localhost:4000/api/health`
- Native WebSocket: `ws://localhost:4000/ws?matchId=demo&since=0`

### Option B — Local Dev (VS Code: Maven + Vite)
1. **Start MySQL 8** (Docker or local MySQL service):
   ```bash
   docker compose up -d mysql
   ```
2. **Run all 11 backend JUnit 5 test suites:**
   ```bash
   cd backend
   mvn test
   ```
3. **Start Spring Boot API (Terminal 1):**
   ```bash
   cd backend
   mvn spring-boot:run
   ```
4. **Start React + Vite Frontend (Terminal 2):**
   ```bash
   cd frontend
   npm install
   npm run dev
   ```
   Open `http://localhost:5173` (Vite automatically proxies `/api` and `/ws` to `localhost:4000`).

## Demo Match: India (IND) vs Australia (AUS) & Safe Database Migration
- The always-live `demo` match is configured as **India (IND) vs Australia (AUS)** at the Melbourne Cricket Ground (MCG) with full 11-player squads.
- **Upgrading an existing Phase 2 MySQL database:** Flyway automatically applies `backend/src/main/resources/db/migration/V2__configure_demo_match_ind_vs_aus.sql` on startup.
  - Upserts `IND` and `AUS` teams and all 22 players.
  - Cleans legacy `demo` match dependent rows (`prediction_scores`, `predictions`, `commentaries`, `balls`, `chat_messages`, `innings`) **only if** `demo` still references old fictional teams (`MUM`/`BLR`), and resets `demo` cleanly to `IND vs AUS`.
  - Preserves all existing `users` and any non-`demo` matches.
  - Safe & idempotent on restart: once `demo` is `IND vs AUS`, live balls and predictions are never wiped.

## Default Seeded Admin Account (Local Dev)
- Email: `admin@krikbuzz.live`
- Password: `ChangeMeAdmin123!` (or your `ADMIN_PASSWORD` env var)

## Documentation
- Backend API Reference: `backend/docs/API.md`
- Race-Safe WebSocket Replay: `backend/docs/WEBSOCKET_REPLAY.md`
- 20-Minute Walkthrough Prep: `backend/docs/WALKTHROUGH.md`
- Cloud Deployment Guide: `docs/DEPLOYMENT.md`

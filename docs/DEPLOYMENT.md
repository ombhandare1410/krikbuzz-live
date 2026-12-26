# Krikbuzz Live — Production Deployment Guide

The evaluator tests your **public live link** against both the frontend UI and the exact REST + WebSocket contract (`/api/health`, `/api/matches/demo/balls`, `/ws?matchId=demo&since=<seq>`).

## Recommended Setup (Single Public Domain — Easiest for Evaluator!)
Because the evaluator hits a single base URL for both web UI and `/api/*` + `/ws`, serving `frontend` via Nginx reverse-proxying `/api` and `/ws`—or deploying on **Railway** / **Render**—works best.

### Option 1: Railway (Recommended — Supports MySQL + Docker + WebSockets)
1. Push the `krikbuzz-live` repository to GitHub.
2. Create a Railway project and add:
   - **MySQL** service (copy `MYSQLHOST`, `MYSQLPORT`, `MYSQLDATABASE`, `MYSQLUSER`, `MYSQLPASSWORD`).
   - **Backend (`backend/Dockerfile`)** service with env vars:
     - `PORT=4000`
     - `DATABASE_URL=jdbc:mysql://${MYSQLHOST}:${MYSQLPORT}/${MYSQLDATABASE}?useSSL=true&allowPublicKeyRetrieval=true&serverTimezone=UTC`
     - `DATABASE_USERNAME=${MYSQLUSER}`
     - `DATABASE_PASSWORD=${MYSQLPASSWORD}`
     - `JWT_SECRET=<strong-32-char-random-string>`
     - `ADMIN_EMAIL=admin@krikbuzz.live`
     - `ADMIN_PASSWORD=<strong-password>`
     - `GEMINI_API_KEY=<your-gemini-key>`
     - `GEMINI_MODEL=gemini-3.5-flash-lite`
     - `CORS_ORIGINS=https://<your-frontend-domain>`
   - **Frontend (Vercel or Railway Static/Docker)** with build env vars:
     - `VITE_API_URL=https://<your-backend-railway-url>`
     - `VITE_WS_URL=wss://<your-backend-railway-url>`

### Option 2: Single-Origin Deployment (Best if Evaluator Tests One URL)
Deploy `backend` + `frontend` behind Railway/Render/VM using `docker-compose.yml` where `frontend/nginx.conf` proxies `/api/*` and `/ws` directly to `api:4000`, so `https://your-domain.com/` serves the UI, `https://your-domain.com/api/health` returns `{"status":"ok"}`, and `wss://your-domain.com/ws?matchId=demo` streams WebSockets on the exact same origin.

## Post-Deployment Verification Checklist
1. `curl https://<API_URL>/api/health` → `{"status":"ok"}`
2. `curl https://<API_URL>/api/matches/demo/balls?since=0` → returns live balls with increasing `seq`.
3. Open `https://<WEB_URL>/match/demo` on phone & desktop: verify live score updates every ~2.5s without refresh.
4. Toggle Airplane Mode / Offline in Chrome DevTools → reconnect → verify missed balls replay cleanly.
5. Sign up as a fan, predict next over, send a safe chat message, test an abusive chat message (confirm HTTP 422), and ask "Who is the top scorer?" + "What is the weather?" in Ask the Match.

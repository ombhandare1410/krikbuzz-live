# Krikbuzz Live (Spring Boot + MySQL) — Complete Backend API Reference

Base URL (local): `http://localhost:4000`

## Health
- `GET /api/health` → `200 OK` `{ "status": "ok" }`

## Authentication
- `POST /api/auth/signup` — `{"email","password","name"}` → `201` `{"token","user":{"id","email","name","role":"FAN"}}`
- `POST /api/auth/login` — `{"email","password"}` → `200` `{"token","user":{...}}`
- `GET /api/auth/me` *(Bearer token)* → `200` `{"user":{...}}`

## Matches, Scorecards & Live Feed
- `GET /api/matches` → `200` `{"matches":[...]}`
- `GET /api/matches/{id}` → Full match metadata, live scoreboard, Match Pulse telemetry, and AI innings summaries.
- `GET /api/matches/{id}/state` → Lightweight live state, `lastSeq`, `scoreboard`, `pulse`, `simulator`, `connectedFans`.
- `GET /api/matches/{id}/scorecard` → Derived batting/bowling scorecards, extras breakdown, partnerships, overs summary.
- `GET /api/matches/{id}/balls?since=<seq>&limit=<n>` → `200` `{"balls":[...]}` (every ball after `since`, sorted ascending).
- `POST /api/matches/{id}/simulate` *(ADMIN Bearer token)* — `{"action":"ball"|"pause"|"resume"}` → `200`.

## Predictions & Leaderboard (M4)
- `POST /api/matches/{id}/predictions` *(Bearer token)*
  - Body: `{"innings": 1, "over": 5, "bucket": "6-10"}` (`bucket` ∈ `"0-5"`, `"6-10"`, `"11+"`)
  - `201 Created` on success
  - `400 Bad Request` if over already started/completed (server-side lock)
  - `409 Conflict` if fan already predicted that over
- `GET /api/matches/{id}/predictions/me` *(Bearer token)* → `200` `{"predictions":[...]}`
- `GET /api/matches/{id}/leaderboard` → `200` `{"leaderboard":[{"rank","userId","name","totalPoints","correctPredictions","totalPredictions","accuracy","streak","recentPoints"}]}`

## Fan Chat (M5)
- `GET /api/matches/{id}/chat` → `200` `{"messages":[...]}` (last 60 messages)
- `POST /api/matches/{id}/chat` *(Bearer token)*
  - Body: `{"text": "What a shot!"}`
  - `201 Created` + real-time WebSocket broadcast (`"type": "chat"`)
  - `422 Unprocessable Entity` if blocked by deterministic/Gemini abuse moderation
  - `429 Too Many Requests` (with `Retry-After`) if exceeding 5 messages per 10 seconds

## Ask the Match (M6b)
- `POST /api/matches/{id}/ask`
  - Body: `{"question": "Who is the top scorer?"}`
  - `200 OK` `{"answer": "...", "provider": "gemini|deterministic", "snapshotSeq": 42}`

## Admin Overview
- `GET /api/admin/overview` *(ADMIN Bearer token)* → Simulator status, connected fan counts, table totals, demo match snapshot, recent ball events.

## Native WebSocket (`/ws?matchId=<id>&since=<seq>`)
Emits JSON messages distinguished by `"type"`:
- `"ball"` — live or replayed delivery with strictly monotonic `"seq"`
- `"commentary"` — async AI commentary update (`seq`, `text`, `provider`)
- `"chat"` — moderated real-time fan message
- `"leaderboard"` — updated rankings after an over is scored
- `"innings_summary"` — G2 innings recap with 3 highlights

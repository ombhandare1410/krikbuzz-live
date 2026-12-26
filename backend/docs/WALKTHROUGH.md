# 20-Minute Technical Walkthrough Preparation Guide

Grounded directly in the actual Java (Spring Boot + MySQL) classes shipped in this repository.

## 1. How does a reconnecting fan get every missed ball in order before live ones?
Look at `MatchWebSocketHandler.java`:
1. In `afterConnectionEstablished`, we parse `matchId` and `since` from `/ws?matchId=demo&since=100`.
2. **Before** querying MySQL, we register `TrackedClient(session, matchId, replaying=true, lastDeliveredSeq=100)` in `rooms.get(matchId)`.
3. Any live ball broadcast during the DB query sees `client.replaying == true` and appends to `client.liveBuffer` under `synchronized (client)` — zero missed balls.
4. A background replay worker queries `ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, 100)`.
5. Under `synchronized (client)`, we send all DB rows where `row.seq > lastDeliveredSeq`, then sort `liveBuffer` by `seq ASC`, drop any duplicates where `buffered.seq <= lastDeliveredSeq`, send the rest, flush `eventBuffer`, and flip `replaying = false`.
6. Also, `BallSimulatorService` commits the MySQL transaction via `TransactionTemplate` **before** calling `wsHandler.broadcastBall(...)`, ensuring no client can query MySQL and miss an uncommitted ball.

## 2. How do you stop the AI from inventing match statistics?
Look at `AskMatchService.java` and `GeminiService.java`:
1. **No raw DB/SQL access for the LLM:** `AskMatchService.buildFactSheet(matchId)` queries MySQL through JPA and computes exact totals, run rates, batting/bowling tables, top scorer, top bowler, last over, and last ball in deterministic Java (`CricketScoringEngine`).
2. **Strict Fact-Sheet Grounding:** Only that verified `MatchFactSheet` JSON is passed to Gemini with strict system rules: never extrapolate or invent numbers/players, and refuse anything missing with `"I cannot determine that from the available match data."`
3. **Prompt Injection & Out-of-Scope Guards:** `isPromptInjection(...)` blocks instruction-override attempts before calling Gemini, and `OUT_OF_SCOPE_PATTERN` catches unavailable external facts (weather, toss, ball speed, external players) in the deterministic fallback path.
4. **Single-Ball Commentary (`M6a`):** `generateBallCommentary` only passes the single ball's JSON fields—never match history or external context—so it cannot fabricate career milestones.

## 3. Why does AI commentary never block the live score feed?
In `BallSimulatorService.simulateSingleBall`:
1. Persist ball + update innings atomically in MySQL (`TransactionTemplate`).
2. Call `wsHandler.broadcastBall(...)` **immediately** (sub-50ms fan-out).
3. Call `asyncAiService.generateAndBroadcastCommentaryAsync(...)`, which is annotated `@Async("aiTaskExecutor")` (backed by a dedicated 4–12 thread pool in `AsyncConfig.java`). Even if Gemini takes 4 seconds or times out, the scoreboard updates instantaneously and commentary arrives separately as a `"type": "commentary"` WebSocket message.

## 4. How do you enforce prediction locking and prevent duplicate predictions?
Look at `PredictionService.submitPrediction` and `V1__init_schema.sql`:
1. **Server-side over lock:** Checks `innings < match.currentInnings`, checks `ballRepository.existsByMatchIdAndCycleNumberAndInningsNumberAndOverNumber(...)` (if even 1 ball—including a wide—has been bowled in that over, it returns HTTP `400`), and checks `over <= completedOvers`.
2. **Two layers of duplicate prevention:** Application-level `existsByUserIdAndMatchIdAndCycleNumberAndInningsNumberAndOverNumber(...)` PLUS MySQL unique constraint `uq_predictions_user_over (user_id, match_id, cycle_number, innings_number, over_number)` catching concurrent race inserts and returning HTTP `409 Conflict`.

## 5. How does Fan Chat rate limiting and moderation work if Gemini fails?
Look at `ChatRateLimiter.java`, `ChatService.java`, and `GeminiService.java`:
- **Rate Limit:** Per-user sliding window (`Deque<Long>`) synchronized per user key, allowing max 5 timestamps in any 10,000 ms window; 6th request gets HTTP `429` with `Retry-After`.
- **Two-Stage Moderation:** Stage 1 runs `checkDeterministicAbuse` (regex + leetspeak normalization for profanity/slurs/threats) synchronously before Gemini—so even if Gemini is down or unconfigured, obvious abuse is still blocked with HTTP `422`. Stage 2 calls Gemini for contextual harassment/hate classification.

## 6. What breaks first at 100,000 concurrent fans, and how would you scale it?
1. **First bottleneck — Single-instance OS sockets & memory/CPU fan-out:** One Spring Boot Tomcat/NIO instance hits Linux file-descriptor limits (`ulimit -n`), heap pressure (100k `WebSocketSession` buffers), and single-loop JSON write amplification (`wsHandler.broadcastBall` iterating 100k sockets synchronously).
2. **Second bottleneck — Reconnect thundering herd on MySQL:** If 100k fans drop network simultaneously during a wicket and reconnect with `?since=X`, 100k parallel `SELECT * FROM balls WHERE match_id='demo' AND seq > X` queries would saturate MySQL's connection pool (`HikariCP`, default 10 connections).
3. **Third bottleneck — Per-user chat/prediction bursts & LLM rate limits:** Thousands of chat messages/sec hitting Gemini API quotas and MySQL write locks; in-memory `ChatRateLimiter` doesn't share state across instances.
4. **How to scale to 100k+:**
   - **Horizontal WS Gateway Tier + Redis Pub/Sub (or Kafka):** Run 10–20 stateless WebSocket gateway pods behind an L4/L7 load balancer; simulator publishes each ball once to Redis Pub/Sub (`krikbuzz:match:demo`), and each gateway fans out to its ~5k–10k local sockets asynchronously.
   - **Redis Sorted Set (`ZSET`) Replay Cache:** Cache the last 500 balls in Redis keyed by `seq` score (`ZRANGEBYSCORE match:demo:balls (since +inf`) so 100k reconnects serve from RAM in <1ms instead of hitting MySQL.
   - **Redis Sliding-Window Rate Limiter & Async Queues:** Move `ChatRateLimiter` to Redis Lua scripts and decouple chat/commentary LLM calls with a bounded worker queue + circuit breaker.

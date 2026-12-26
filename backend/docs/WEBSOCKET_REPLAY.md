# Race-Safe WebSocket Reconnect Replay (Spring Boot)

Implemented in `src/main/java/com/krikbuzz/websocket/MatchWebSocketHandler.java`.

## Why Naive Replay Fails
If a handler queries MySQL for `seq > since` first and only adds the session to the broadcast room afterward, any live ball emitted during the DB query is lost. Conversely, broadcasting live balls immediately while DB replay is still streaming delivers balls out of order or duplicates them.

## High-Water-Mark Buffered Replay Protocol
1. In `afterConnectionEstablished`, parse `matchId` and `since` from the handshake URI.
2. Immediately register `TrackedClient(session, matchId, replaying=true, lastDeliveredSeq=since)` inside `rooms.get(matchId)` **before** querying MySQL.
3. Any live ball broadcast while `client.replaying == true` acquires `synchronized (client)` and appends to `client.liveBuffer`.
4. An async replay worker fetches `ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, since)`.
5. Inside `synchronized (client)`:
   - Every DB row with `seq > client.lastDeliveredSeq` is written to the socket and advances `lastDeliveredSeq`.
   - `client.liveBuffer` is sorted by `seq ASC`; any ball with `seq <= lastDeliveredSeq` is skipped (zero duplicates), and remaining balls are written in order.
   - `client.replaying` flips to `false`.
6. Subsequent live broadcasts acquire `synchronized (client)` and send only if `event.seq() > client.lastDeliveredSeq`.
7. Additionally, `BallSimulatorService` commits the database transaction (`TransactionTemplate`) **before** calling `wsHandler.broadcastBall(...)`, guaranteeing that any reconnecting client querying MySQL sees every broadcast ball.

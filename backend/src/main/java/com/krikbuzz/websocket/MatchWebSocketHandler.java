package com.krikbuzz.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.BallEventDto;
import com.krikbuzz.model.Ball;
import com.krikbuzz.repository.BallRepository;
import com.krikbuzz.scoring.CricketScoringEngine;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Native WebSocket Hub mounted at `/ws?matchId=<id>&since=<seq>`.
 *
 * RACE-SAFE HIGH-WATER-MARK REPLAY PROTOCOL:
 * 1. Register TrackedClient in the match room with `replaying = true` and `lastDeliveredSeq = sinceSeq`
 *    BEFORE querying MySQL.
 * 2. While `replaying == true`, any live ball broadcast appends to `client.liveBuffer` and any
 *    non-ball event (chat, commentary, leaderboard, innings_summary) appends to `client.eventBuffer`.
 * 3. Query MySQL (`seq > sinceSeq ORDER BY seq ASC`) on an async replay worker.
 * 4. Under `synchronized (client)`:
 *    a) Stream every DB ball where `seq > lastDeliveredSeq`, advancing `lastDeliveredSeq`.
 *    b) Sort `liveBuffer` by `seq ASC`, drop duplicates where `seq <= lastDeliveredSeq`, and stream the rest.
 *    c) Flush `eventBuffer`.
 *    d) Flip `replaying = false`.
 * 5. Future live broadcasts acquire `synchronized (client)` and send only if `ball.seq() > lastDeliveredSeq`.
 */
@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHandler.class);

    private final BallRepository ballRepository;
    private final CricketScoringEngine scoringEngine;
    private final ObjectMapper objectMapper;

    private final ConcurrentHashMap<String, Set<TrackedClient>> rooms = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, TrackedClient> sessionIndex = new ConcurrentHashMap<>();
    private final ExecutorService replayExecutor = Executors.newCachedThreadPool();

    private volatile long testReplayDelayMs = 0;

    public MatchWebSocketHandler(
        BallRepository ballRepository,
        CricketScoringEngine scoringEngine,
        ObjectMapper objectMapper
    ) {
        this.ballRepository = ballRepository;
        this.scoringEngine = scoringEngine;
        this.objectMapper = objectMapper;
    }

    public void setTestReplayDelayMs(long delayMs) {
        this.testReplayDelayMs = Math.max(0, delayMs);
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        URI uri = session.getUri();
        Map<String, String> query = uri != null
            ? UriComponentsBuilder.fromUri(uri).build().getQueryParams().toSingleValueMap()
            : Collections.emptyMap();

        String matchId = query.getOrDefault("matchId", "demo");
        if (matchId.isBlank()) matchId = "demo";

        Integer sinceSeq = parseSince(query.get("since"));
        boolean needsReplay = sinceSeq != null;

        TrackedClient client = new TrackedClient(
            session,
            matchId,
            needsReplay,
            needsReplay ? sinceSeq : 0
        );

        sessionIndex.put(session.getId(), client);
        rooms.computeIfAbsent(matchId, k -> ConcurrentHashMap.newKeySet()).add(client);

        if (needsReplay) {
            final String targetMatch = matchId;
            final int fromSeq = sinceSeq;
            replayExecutor.submit(() -> executeRaceSafeReplay(client, targetMatch, fromSeq));
        }
    }

    private void executeRaceSafeReplay(TrackedClient client, String matchId, int sinceSeq) {
        try {
            List<Ball> missedRows = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, sinceSeq);

            if (testReplayDelayMs > 0) {
                Thread.sleep(testReplayDelayMs);
            }

            synchronized (client) {
                if (!client.session.isOpen()) return;

                for (Ball row : missedRows) {
                    if (row.getSeq() <= client.lastDeliveredSeq) continue;
                    sendBallLocked(client, toBallEventDto(row));
                    client.lastDeliveredSeq = row.getSeq();
                }

                client.liveBuffer.sort(Comparator.comparingInt(BallEventDto::seq));
                for (BallEventDto buffered : client.liveBuffer) {
                    if (buffered.seq() <= client.lastDeliveredSeq) continue;
                    sendBallLocked(client, buffered);
                    client.lastDeliveredSeq = buffered.seq();
                }
                client.liveBuffer.clear();

                for (String rawEvent : client.eventBuffer) {
                    sendTextLocked(client, rawEvent);
                }
                client.eventBuffer.clear();

                client.replaying = false;
            }
        } catch (Exception ex) {
            log.error("WebSocket replay failed for match={} session={}", matchId, client.session.getId(), ex);
            synchronized (client) {
                client.replaying = false;
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        cleanupSession(session.getId());
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        cleanupSession(session.getId());
    }

    private void cleanupSession(String sessionId) {
        TrackedClient client = sessionIndex.remove(sessionId);
        if (client != null) {
            Set<TrackedClient> room = rooms.get(client.matchId);
            if (room != null) {
                room.remove(client);
            }
        }
    }

    public void broadcastBall(String matchId, BallEventDto event) {
        Set<TrackedClient> room = rooms.get(matchId);
        if (room == null || room.isEmpty()) return;

        String serialized;
        try {
            serialized = objectMapper.writeValueAsString(event);
        } catch (Exception ex) {
            log.error("Failed to serialize ball event seq={}", event.seq(), ex);
            return;
        }

        for (TrackedClient client : room) {
            synchronized (client) {
                if (!client.session.isOpen()) {
                    cleanupSession(client.session.getId());
                    continue;
                }
                if (client.replaying) {
                    client.liveBuffer.add(event);
                } else if (event.seq() > client.lastDeliveredSeq) {
                    sendTextLocked(client, serialized);
                    client.lastDeliveredSeq = event.seq();
                }
            }
        }
    }

    public void broadcastEvent(String matchId, Map<String, Object> event) {
        Set<TrackedClient> room = rooms.get(matchId);
        if (room == null || room.isEmpty()) return;

        String serialized;
        try {
            serialized = objectMapper.writeValueAsString(event);
        } catch (Exception ex) {
            log.error("Failed to serialize WS event type={}", event.get("type"), ex);
            return;
        }

        for (TrackedClient client : room) {
            synchronized (client) {
                if (!client.session.isOpen()) {
                    cleanupSession(client.session.getId());
                    continue;
                }
                if (client.replaying) {
                    client.eventBuffer.add(serialized);
                } else {
                    sendTextLocked(client, serialized);
                }
            }
        }
    }

    public BallEventDto toBallEventDto(Ball b) {
        String oversDisplay = scoringEngine.formatOvers(b.getTeamLegalBalls());
        double runRate = scoringEngine.calculateRunRate(b.getTeamRuns(), b.getTeamLegalBalls());

        Map<String, Object> extras = new LinkedHashMap<>();
        extras.put("runs", b.getExtraRuns());
        extras.put("type", b.getExtraType().name());

        Map<String, Object> totalScore = new LinkedHashMap<>();
        totalScore.put("runs", b.getTeamRuns());
        totalScore.put("wickets", b.getTeamWickets());
        totalScore.put("overs", oversDisplay);
        totalScore.put("legalBalls", b.getTeamLegalBalls());
        totalScore.put("runRate", runRate);

        return new BallEventDto(
            "ball",
            b.getSeq(),
            b.getMatchId(),
            b.getCycleNumber(),
            b.getInningsNumber(),
            b.getOverNumber(),
            b.getBallNumber(),
            b.isLegal(),
            b.getRuns(),
            b.getBatsmanRuns(),
            extras,
            b.getExtraRuns(),
            b.getExtraType().name(),
            b.isWicket(),
            b.getWicketType(),
            b.getDismissedName(),
            b.getBatterName(),
            b.getNonStrikerName(),
            b.getBowlerName(),
            b.getBattingTeam(),
            b.getBowlingTeam(),
            totalScore,
            b.getTeamRuns(),
            b.getTeamWickets(),
            b.getTeamLegalBalls(),
            oversDisplay,
            runRate,
            b.getCommentaryText(),
            b.getCreatedAt() != null ? b.getCreatedAt().toString() : null
        );
    }

    public int getConnectedCount(String matchId) {
        Set<TrackedClient> room = rooms.get(matchId);
        return room != null ? room.size() : 0;
    }

    public int getTotalConnectedCount() {
        return sessionIndex.size();
    }

    private void sendBallLocked(TrackedClient client, BallEventDto dto) throws IOException {
        sendTextLocked(client, objectMapper.writeValueAsString(dto));
    }

    private void sendTextLocked(TrackedClient client, String json) {
        try {
            if (client.session.isOpen()) {
                client.session.sendMessage(new TextMessage(json));
            }
        } catch (IOException ex) {
            cleanupSession(client.session.getId());
        }
    }

    private Integer parseSince(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return Math.max(0, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException ex) {
            return null;
        }
    }

    private static class TrackedClient {
        final WebSocketSession session;
        final String matchId;
        boolean replaying;
        int lastDeliveredSeq;
        final List<BallEventDto> liveBuffer = new ArrayList<>();
        final List<String> eventBuffer = new ArrayList<>();

        TrackedClient(WebSocketSession session, String matchId, boolean replaying, int lastDeliveredSeq) {
            this.session = session;
            this.matchId = matchId;
            this.replaying = replaying;
            this.lastDeliveredSeq = lastDeliveredSeq;
        }
    }
}

package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.simulator.BallSimulatorService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.*;
import java.util.concurrent.*;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketReplayTest {

    @LocalServerPort private int port;
    @Autowired private BallSimulatorService simulatorService;
    @Autowired private MatchWebSocketHandler wsHandler;
    @Autowired private ObjectMapper objectMapper;

    @AfterEach
    void resetDelay() {
        wsHandler.setTestReplayDelayMs(0);
    }

    @Test
    void broadcastsToMultipleClientsAndReplaysMissedBallsBeforeLiveUnderForcedRaceCondition() throws Exception {
        HttpClient httpClient = HttpClient.newHttpClient();

        // 1. Multi-client live broadcast test
        List<Integer> c1Seqs = Collections.synchronizedList(new ArrayList<>());
        List<Integer> c2Seqs = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch liveLatch = new CountDownLatch(2);

        WebSocket ws1 = openClient(httpClient, "matchId=demo", c1Seqs, liveLatch, 1);
        WebSocket ws2 = openClient(httpClient, "matchId=demo", c2Seqs, liveLatch, 1);

        var anchor = simulatorService.simulateSingleBall("demo");
        assertThat(liveLatch.await(5, TimeUnit.SECONDS)).isTrue();
        assertThat(c1Seqs).containsExactly(anchor.ball().seq());
        assertThat(c2Seqs).containsExactly(anchor.ball().seq());

        ws1.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();
        ws2.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();

        // 2. Reconnect replay + forced 150ms DB replay delay race condition test
        int disconnectSeq = anchor.ball().seq();
        var m1 = simulatorService.simulateSingleBall("demo");
        var m2 = simulatorService.simulateSingleBall("demo");
        var m3 = simulatorService.simulateSingleBall("demo");

        wsHandler.setTestReplayDelayMs(150);

        List<Integer> reconnectedSeqs = Collections.synchronizedList(new ArrayList<>());
        CountDownLatch replayAndLiveLatch = new CountDownLatch(5);
        WebSocket reconnected = openClient(
            httpClient,
            "matchId=demo&since=" + disconnectSeq,
            reconnectedSeqs,
            replayAndLiveLatch,
            5
        );

        // Emit 2 live balls RIGHT IN THE MIDDLE of the 150ms DB replay window
        Thread.sleep(40);
        var live1 = simulatorService.simulateSingleBall("demo");
        var live2 = simulatorService.simulateSingleBall("demo");

        assertThat(replayAndLiveLatch.await(5, TimeUnit.SECONDS)).isTrue();
        reconnected.sendClose(WebSocket.NORMAL_CLOSURE, "done").join();

        // Strictly ordered [m1, m2, m3, live1, live2] — replay BEFORE live, zero gaps, zero duplicates
        assertThat(reconnectedSeqs).containsExactly(
            m1.ball().seq(), m2.ball().seq(), m3.ball().seq(), live1.ball().seq(), live2.ball().seq()
        );
    }

    private WebSocket openClient(
        HttpClient client,
        String query,
        List<Integer> targetList,
        CountDownLatch latch,
        int expectedCount
    ) {
        StringBuilder frameBuf = new StringBuilder();
        return client.newWebSocketBuilder()
            .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws?" + query), new WebSocket.Listener() {
                @Override
                public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                    frameBuf.append(data);
                    if (last) {
                        String json = frameBuf.toString();
                        frameBuf.setLength(0);
                        try {
                            JsonNode node = objectMapper.readTree(json);
                            if ("ball".equals(node.path("type").asText())) {
                                targetList.add(node.get("seq").asInt());
                                if (targetList.size() <= expectedCount) {
                                    latch.countDown();
                                }
                            }
                        } catch (Exception ignored) {}
                    }
                    webSocket.request(1);
                    return CompletableFuture.completedFuture(null);
                }
            }).join();
    }
}

package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.simulator.BallSimulatorService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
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
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class WebSocketPerformanceTest {

    @LocalServerPort private int port;
    @Autowired private BallSimulatorService simulatorService;
    @Autowired private MatchWebSocketHandler wsHandler;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void deliversConsecutiveBallsTo50ConcurrentClientsWithin1SecondAnd100PercentCompleteness() throws Exception {
        final int clientCount = 50;
        final int ballCount = 3;

        HttpClient httpClient = HttpClient.newHttpClient();
        List<WebSocket> clients = new ArrayList<>(clientCount);
        List<List<Integer>> receivedPerClient = new ArrayList<>(clientCount);
        List<Long> latenciesMs = Collections.synchronizedList(new ArrayList<>());
        AtomicLong ballSentAtMs = new AtomicLong();
        CountDownLatch totalEventsLatch = new CountDownLatch(clientCount * ballCount);

        for (int i = 0; i < clientCount; i++) {
            List<Integer> seqs = Collections.synchronizedList(new ArrayList<>());
            receivedPerClient.add(seqs);
            StringBuilder buf = new StringBuilder();

            WebSocket ws = httpClient.newWebSocketBuilder()
                .buildAsync(URI.create("ws://127.0.0.1:" + port + "/ws?matchId=demo"), new WebSocket.Listener() {
                    @Override
                    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
                        buf.append(data);
                        if (last) {
                            String payload = buf.toString();
                            buf.setLength(0);
                            try {
                                JsonNode node = objectMapper.readTree(payload);
                                if ("ball".equals(node.path("type").asText())) {
                                    seqs.add(node.get("seq").asInt());
                                    latenciesMs.add(Math.max(0, System.currentTimeMillis() - ballSentAtMs.get()));
                                    totalEventsLatch.countDown();
                                }
                            } catch (Exception ignored) {}
                        }
                        webSocket.request(1);
                        return CompletableFuture.completedFuture(null);
                    }
                }).join();
            clients.add(ws);
        }

        // Wait briefly for all 50 server-side sessions to finish registration
        long waitDeadline = System.currentTimeMillis() + 3000;
        while (wsHandler.getConnectedCount("demo") < clientCount && System.currentTimeMillis() < waitDeadline) {
            Thread.sleep(20);
        }
        assertThat(wsHandler.getConnectedCount("demo")).isGreaterThanOrEqualTo(clientCount);

        List<Integer> expectedSeqs = new ArrayList<>();
        for (int b = 0; b < ballCount; b++) {
            ballSentAtMs.set(System.currentTimeMillis());
            var sim = simulatorService.simulateSingleBall("demo");
            expectedSeqs.add(sim.ball().seq());
            Thread.sleep(80);
        }

        assertThat(totalEventsLatch.await(5, TimeUnit.SECONDS)).isTrue();

        for (WebSocket ws : clients) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "done");
        }

        for (List<Integer> clientSeqs : receivedPerClient) {
            assertThat(clientSeqs).containsExactlyElementsOf(expectedSeqs);
        }

        List<Long> sorted = new ArrayList<>(latenciesMs);
        Collections.sort(sorted);
        long maxLatency = sorted.get(sorted.size() - 1);
        long p95Latency = sorted.get((int) (sorted.size() * 0.95));

        System.out.printf(
            "[Perf] 50 clients x %d balls | completeness=100%% | p95=%dms | max=%dms%n",
            ballCount, p95Latency, maxLatency
        );

        assertThat(sorted).hasSize(clientCount * ballCount);
        assertThat(maxLatency).isLessThan(1000L);
    }
}

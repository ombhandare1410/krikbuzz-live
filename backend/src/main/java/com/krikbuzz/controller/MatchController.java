package com.krikbuzz.controller;

import com.krikbuzz.dto.*;
import com.krikbuzz.security.AuthenticatedUser;
import com.krikbuzz.service.*;
import com.krikbuzz.service.ChatRateLimiter.RateLimitResult;
import com.krikbuzz.simulator.BallSimulatorService;
import com.krikbuzz.simulator.BallSimulatorService.SimulationResult;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchService matchService;
    private final BallSimulatorService simulatorService;
    private final PredictionService predictionService;
    private final ChatService chatService;
    private final AskMatchService askMatchService;

    public MatchController(
        MatchService matchService,
        BallSimulatorService simulatorService,
        PredictionService predictionService,
        ChatService chatService,
        AskMatchService askMatchService
    ) {
        this.matchService = matchService;
        this.simulatorService = simulatorService;
        this.predictionService = predictionService;
        this.chatService = chatService;
        this.askMatchService = askMatchService;
    }

    @GetMapping
    public ResponseEntity<Map<String, Object>> listMatches() {
        return ResponseEntity.ok(Map.of("matches", matchService.listMatches()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<Map<String, Object>> getMatch(@PathVariable("id") String matchId) {
        return ResponseEntity.ok(matchService.getMatchDetails(matchId));
    }

    @GetMapping("/{id}/state")
    public ResponseEntity<Map<String, Object>> getMatchState(@PathVariable("id") String matchId) {
        return ResponseEntity.ok(matchService.getMatchState(matchId));
    }

    @GetMapping("/{id}/scorecard")
    public ResponseEntity<Map<String, Object>> getScorecard(@PathVariable("id") String matchId) {
        return ResponseEntity.ok(matchService.getMatchScorecard(matchId));
    }

    @GetMapping("/{id}/balls")
    public ResponseEntity<Map<String, List<BallEventDto>>> getBalls(
        @PathVariable("id") String matchId,
        @RequestParam(name = "since", defaultValue = "0") int since,
        @RequestParam(name = "limit", defaultValue = "500") int limit
    ) {
        List<BallEventDto> balls = matchService.getBallsSince(matchId, since, limit);
        return ResponseEntity.ok(Map.of("balls", balls));
    }

    @PostMapping("/{id}/predictions")
    public ResponseEntity<Map<String, Object>> submitPrediction(
        @PathVariable("id") String matchId,
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody PredictionRequest request
    ) {
        Map<String, Object> prediction = predictionService.submitPrediction(user.userId(), matchId, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("prediction", prediction));
    }

    @GetMapping("/{id}/predictions/me")
    public ResponseEntity<Map<String, Object>> getMyPredictions(
        @PathVariable("id") String matchId,
        @AuthenticationPrincipal AuthenticatedUser user
    ) {
        return ResponseEntity.ok(Map.of("predictions", predictionService.getUserPredictions(matchId, user.userId())));
    }

    @GetMapping("/{id}/leaderboard")
    public ResponseEntity<Map<String, Object>> getLeaderboard(@PathVariable("id") String matchId) {
        List<LeaderboardEntryDto> leaderboard = predictionService.getMatchLeaderboard(matchId);
        return ResponseEntity.ok(Map.of("leaderboard", leaderboard));
    }

    @GetMapping("/{id}/chat")
    public ResponseEntity<Map<String, Object>> getChatMessages(@PathVariable("id") String matchId) {
        return ResponseEntity.ok(Map.of("messages", chatService.getRecentMessages(matchId)));
    }

    @PostMapping("/{id}/chat")
    public ResponseEntity<Map<String, Object>> postChatMessage(
        @PathVariable("id") String matchId,
        @AuthenticationPrincipal AuthenticatedUser user,
        @Valid @RequestBody ChatRequest request
    ) {
        RateLimitResult rl = chatService.checkRateLimit(user.userId());
        HttpHeaders headers = new HttpHeaders();
        headers.set("X-RateLimit-Limit", String.valueOf(ChatRateLimiter.MAX_MESSAGES));
        headers.set("X-RateLimit-Remaining", String.valueOf(rl.remaining()));

        if (!rl.allowed()) {
            long retryAfterSec = (long) Math.ceil(rl.retryAfterMs() / 1000.0);
            headers.set("Retry-After", String.valueOf(retryAfterSec));
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .headers(headers)
                .body(Map.of(
                    "error", "Rate limit exceeded. Maximum 5 messages per 10 seconds.",
                    "retryAfterMs", rl.retryAfterMs()
                ));
        }

        Map<String, Object> message = chatService.postSafeMessage(matchId, user, request.text());
        return ResponseEntity.status(HttpStatus.CREATED)
            .headers(headers)
            .body(Map.of("message", message));
    }

    @PostMapping("/{id}/ask")
    public ResponseEntity<Map<String, Object>> askMatch(
        @PathVariable("id") String matchId,
        @Valid @RequestBody AskRequest request
    ) {
        return ResponseEntity.ok(askMatchService.ask(matchId, request.question()));
    }

    @PostMapping("/{id}/simulate")
    public ResponseEntity<Map<String, Object>> simulate(
        @PathVariable("id") String matchId,
        @RequestBody(required = false) SimulateRequest request
    ) {
        String action = request != null ? request.normalizedAction() : "ball";
        matchService.getMatchDetails(matchId);

        if ("pause".equals(action)) {
            simulatorService.pause();
            return ResponseEntity.ok(Map.of("simulator", simulatorService.getStatus()));
        }
        if ("resume".equals(action)) {
            simulatorService.resume();
            return ResponseEntity.ok(Map.of("simulator", simulatorService.getStatus()));
        }

        SimulationResult result = simulatorService.simulateSingleBall(matchId);
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("ball", result.ball());
        body.put("overCompleted", result.overCompleted());
        body.put("inningsCompleted", result.inningsCompleted());
        body.put("simulator", simulatorService.getStatus());
        return ResponseEntity.ok(body);
    }
}

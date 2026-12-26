package com.krikbuzz.controller;

import com.krikbuzz.model.Ball;
import com.krikbuzz.repository.*;
import com.krikbuzz.service.GeminiService;
import com.krikbuzz.service.MatchService;
import com.krikbuzz.simulator.BallSimulatorService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.*;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final UserRepository userRepository;
    private final PredictionRepository predictionRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final BallRepository ballRepository;
    private final MatchService matchService;
    private final BallSimulatorService simulatorService;
    private final MatchWebSocketHandler wsHandler;
    private final GeminiService geminiService;

    public AdminController(
        UserRepository userRepository,
        PredictionRepository predictionRepository,
        ChatMessageRepository chatMessageRepository,
        BallRepository ballRepository,
        MatchService matchService,
        BallSimulatorService simulatorService,
        MatchWebSocketHandler wsHandler,
        GeminiService geminiService
    ) {
        this.userRepository = userRepository;
        this.predictionRepository = predictionRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.ballRepository = ballRepository;
        this.matchService = matchService;
        this.simulatorService = simulatorService;
        this.wsHandler = wsHandler;
        this.geminiService = geminiService;
    }

    @GetMapping("/overview")
    public ResponseEntity<Map<String, Object>> overview() {
        List<Ball> recentBalls = ballRepository.findTop15ByMatchIdOrderBySeqDesc("demo");
        List<Map<String, Object>> recentEvents = recentBalls.stream().map(b -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("seq", b.getSeq());
            m.put("innings", b.getInningsNumber());
            m.put("overBall", (b.getOverNumber() - 1) + "." + b.getBallNumber());
            m.put("batterName", b.getBatterName());
            m.put("bowlerName", b.getBowlerName());
            m.put("runs", b.getRuns());
            m.put("extraType", b.getExtraType().name());
            m.put("wicket", b.isWicket());
            m.put("commentary", b.getCommentaryText());
            m.put("createdAt", b.getCreatedAt() != null ? b.getCreatedAt().toString() : null);
            return m;
        }).toList();

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("simulator", simulatorService.getStatus());
        body.put("realtime", Map.of(
            "connectedFans", wsHandler.getTotalConnectedCount(),
            "demoConnectedFans", wsHandler.getConnectedCount("demo")
        ));
        body.put("ai", Map.of("geminiConfigured", geminiService.isGeminiConfigured()));
        body.put("counts", Map.of(
            "totalUsers", userRepository.count(),
            "totalPredictions", predictionRepository.count(),
            "totalChatMessages", chatMessageRepository.count(),
            "totalBalls", ballRepository.count()
        ));
        body.put("demoMatch", matchService.getMatchDetails("demo"));
        body.put("recentEvents", recentEvents);
        return ResponseEntity.ok(body);
    }
}

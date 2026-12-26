package com.krikbuzz.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.BallEventDto;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine;
import com.krikbuzz.scoring.CricketScoringEngine.BatterStats;
import com.krikbuzz.scoring.CricketScoringEngine.BowlerStats;
import com.krikbuzz.scoring.CricketScoringEngine.DerivedScorecard;
import com.krikbuzz.scoring.CricketScoringEngine.OverSummary;
import com.krikbuzz.service.GeminiService.CommentaryResult;
import com.krikbuzz.service.GeminiService.InningsSummaryResult;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

@Service
public class AsyncAiService {

    private static final Logger log = LoggerFactory.getLogger(AsyncAiService.class);

    private final BallRepository ballRepository;
    private final CommentaryRepository commentaryRepository;
    private final InningsRepository inningsRepository;
    private final TeamRepository teamRepository;
    private final CricketScoringEngine scoringEngine;
    private final GeminiService geminiService;
    private final MatchWebSocketHandler wsHandler;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper;

    public AsyncAiService(
        BallRepository ballRepository,
        CommentaryRepository commentaryRepository,
        InningsRepository inningsRepository,
        TeamRepository teamRepository,
        CricketScoringEngine scoringEngine,
        GeminiService geminiService,
        MatchWebSocketHandler wsHandler,
        TransactionTemplate transactionTemplate,
        ObjectMapper objectMapper
    ) {
        this.ballRepository = ballRepository;
        this.commentaryRepository = commentaryRepository;
        this.inningsRepository = inningsRepository;
        this.teamRepository = teamRepository;
        this.scoringEngine = scoringEngine;
        this.geminiService = geminiService;
        this.wsHandler = wsHandler;
        this.transactionTemplate = transactionTemplate;
        this.objectMapper = objectMapper;
    }

    @Async("aiTaskExecutor")
    public void generateAndBroadcastCommentaryAsync(String ballId, BallEventDto ball) {
        generateAndBroadcastCommentarySync(ballId, ball);
    }

    public CommentaryResult generateAndBroadcastCommentarySync(String ballId, BallEventDto ball) {
        try {
            CommentaryResult result = geminiService.generateBallCommentary(ball);
            if (result.text() == null || result.text().isBlank()) {
                return result;
            }

            transactionTemplate.executeWithoutResult(status -> {
                ballRepository.findById(ballId).ifPresent(b -> {
                    b.setCommentaryText(result.text());
                    ballRepository.save(b);
                });

                Commentary row = commentaryRepository.findByBallId(ballId).orElseGet(Commentary::new);
                row.setBallId(ballId);
                row.setMatchId(ball.matchId());
                row.setSeq(ball.seq());
                row.setText(result.text());
                row.setProvider(result.provider());
                commentaryRepository.save(row);
            });

            wsHandler.broadcastEvent(ball.matchId(), Map.of(
                "type", "commentary",
                "matchId", ball.matchId(),
                "seq", ball.seq(),
                "text", result.text(),
                "provider", result.provider()
            ));

            return result;
        } catch (Exception ex) {
            log.error("Async commentary generation failed for match={} seq={}", ball.matchId(), ball.seq(), ex);
            return new CommentaryResult(null, "error");
        }
    }

    @Async("aiTaskExecutor")
    public void generateAndBroadcastInningsSummaryAsync(String matchId, int cycleNumber, int inningsNumber) {
        generateAndBroadcastInningsSummarySync(matchId, cycleNumber, inningsNumber);
    }

    public InningsSummaryResult generateAndBroadcastInningsSummarySync(String matchId, int cycleNumber, int inningsNumber) {
        try {
            Innings innings = inningsRepository
                .findByMatchIdAndCycleNumberAndInningsNumber(matchId, cycleNumber, inningsNumber)
                .orElse(null);
            if (innings == null) return null;

            Team battingTeam = teamRepository.findById(innings.getBattingTeamId()).orElse(null);
            Team bowlingTeam = teamRepository.findById(innings.getBowlingTeamId()).orElse(null);
            String batName = battingTeam != null ? battingTeam.getName() : "Batting Team";
            String bowlName = bowlingTeam != null ? bowlingTeam.getName() : "Bowling Team";

            List<Ball> balls = ballRepository.findByMatchIdAndCycleNumberAndInningsNumberOrderBySeqAsc(
                matchId, cycleNumber, inningsNumber
            );
            DerivedScorecard sc = scoringEngine.deriveScorecard(balls);

            BatterStats topScorer = sc.batters().stream()
                .max(Comparator.comparingInt(BatterStats::runs).thenComparing(Comparator.comparingInt(BatterStats::balls).reversed()))
                .orElse(null);
            BowlerStats topBowler = sc.bowlers().stream()
                .max(Comparator.comparingInt(BowlerStats::wickets).thenComparing(Comparator.comparingInt(BowlerStats::runsConceded).reversed()))
                .orElse(null);
            OverSummary highestOver = sc.overs().stream()
                .max(Comparator.comparingInt(OverSummary::runs))
                .orElse(null);

            InningsSummaryResult summary = geminiService.generateInningsSummary(
                batName,
                bowlName,
                inningsNumber,
                innings.getTotalRuns(),
                innings.getWickets(),
                scoringEngine.formatOvers(innings.getLegalBalls()),
                scoringEngine.calculateRunRate(innings.getTotalRuns(), innings.getLegalBalls()),
                topScorer,
                topBowler,
                highestOver
            );

            String highlightsJson = objectMapper.writeValueAsString(summary.highlights());
            transactionTemplate.executeWithoutResult(status -> {
                inningsRepository.findById(innings.getId()).ifPresent(inn -> {
                    inn.setAiSummary(summary.summary());
                    inn.setHighlightsJson(highlightsJson);
                    inningsRepository.save(inn);
                });
            });

            wsHandler.broadcastEvent(matchId, Map.of(
                "type", "innings_summary",
                "matchId", matchId,
                "cycleNumber", cycleNumber,
                "innings", inningsNumber,
                "summary", summary.summary(),
                "highlights", summary.highlights()
            ));

            return summary;
        } catch (Exception ex) {
            log.error("Async innings summary failed for match={} innings={}", matchId, inningsNumber, ex);
            return null;
        }
    }
}

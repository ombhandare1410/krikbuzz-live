package com.krikbuzz.service;

import com.krikbuzz.dto.BallEventDto;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine;
import com.krikbuzz.scoring.CricketScoringEngine.BatterStats;
import com.krikbuzz.scoring.CricketScoringEngine.BowlerStats;
import com.krikbuzz.scoring.CricketScoringEngine.DerivedScorecard;
import com.krikbuzz.scoring.CricketScoringEngine.OverSummary;
import com.krikbuzz.service.GeminiService.AskResult;
import com.krikbuzz.service.GeminiService.MatchFactSheet;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class AskMatchService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final TeamRepository teamRepository;
    private final CricketScoringEngine scoringEngine;
    private final MatchWebSocketHandler wsHandler;
    private final GeminiService geminiService;

    public AskMatchService(
        MatchRepository matchRepository,
        InningsRepository inningsRepository,
        BallRepository ballRepository,
        TeamRepository teamRepository,
        CricketScoringEngine scoringEngine,
        MatchWebSocketHandler wsHandler,
        GeminiService geminiService
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.teamRepository = teamRepository;
        this.scoringEngine = scoringEngine;
        this.wsHandler = wsHandler;
        this.geminiService = geminiService;
    }

    public MatchFactSheet buildFactSheet(String matchId) {
        CricketMatch match = matchRepository.findById(matchId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found."));

        Team teamA = teamRepository.findById(match.getTeamAId()).orElseThrow();
        Team teamB = teamRepository.findById(match.getTeamBId()).orElseThrow();

        Innings currentInnings = inningsRepository
            .findByMatchIdAndCycleNumberAndInningsNumber(matchId, match.getCurrentCycle(), match.getCurrentInnings())
            .orElse(null);

        Team battingTeam = (currentInnings != null && currentInnings.getBattingTeamId().equals(teamB.getId())) ? teamB : teamA;
        Team bowlingTeam = battingTeam.getId().equals(teamA.getId()) ? teamB : teamA;

        List<Ball> inningsBalls = ballRepository.findByMatchIdAndCycleNumberAndInningsNumberOrderBySeqAsc(
            matchId, match.getCurrentCycle(), match.getCurrentInnings()
        );
        DerivedScorecard sc = scoringEngine.deriveScorecard(inningsBalls);

        int runs = currentInnings != null ? currentInnings.getTotalRuns() : 0;
        int wickets = currentInnings != null ? currentInnings.getWickets() : 0;
        int legalBalls = currentInnings != null ? currentInnings.getLegalBalls() : 0;
        Integer target = currentInnings != null ? currentInnings.getTarget() : null;
        Integer runsNeeded = target != null ? Math.max(0, target - runs) : null;
        Integer ballsRemaining = target != null ? Math.max(0, (match.getMaxOvers() * 6) - legalBalls) : null;
        Double rrr = (runsNeeded != null && ballsRemaining != null)
            ? scoringEngine.calculateRequiredRunRate(runsNeeded, ballsRemaining)
            : null;

        List<BatterStats> sortedBatters = sc.batters().stream()
            .sorted(Comparator.comparingInt(BatterStats::runs).reversed().thenComparingInt(BatterStats::balls))
            .toList();
        List<BowlerStats> sortedBowlers = sc.bowlers().stream()
            .sorted(Comparator.comparingInt(BowlerStats::wickets).reversed().thenComparingInt(BowlerStats::runsConceded))
            .toList();

        List<OverSummary> completedOvers = sc.overs().stream().filter(OverSummary::complete).toList();
        OverSummary lastOver = !completedOvers.isEmpty()
            ? completedOvers.get(completedOvers.size() - 1)
            : (!sc.overs().isEmpty() ? sc.overs().get(sc.overs().size() - 1) : null);

        OverSummary highestOver = sc.overs().stream()
            .max(Comparator.comparingInt(OverSummary::runs))
            .orElse(null);

        Ball latestBallRow = !inningsBalls.isEmpty() ? inningsBalls.get(inningsBalls.size() - 1) : null;
        BallEventDto latestBallDto = latestBallRow != null ? wsHandler.toBallEventDto(latestBallRow) : null;

        return new MatchFactSheet(
            match.getId(),
            match.getTitle(),
            match.getVenue(),
            match.getStatus().name(),
            match.getCurrentCycle(),
            match.getCurrentInnings(),
            battingTeam.getName(),
            bowlingTeam.getName(),
            runs + "/" + wickets,
            runs,
            wickets,
            scoringEngine.formatOvers(legalBalls),
            legalBalls,
            scoringEngine.calculateRunRate(runs, legalBalls),
            target,
            runsNeeded,
            rrr,
            latestBallRow != null ? latestBallRow.getBatterName() : null,
            latestBallRow != null ? latestBallRow.getNonStrikerName() : null,
            latestBallRow != null ? latestBallRow.getBowlerName() : null,
            sc.currentPartnership(),
            !sortedBatters.isEmpty() ? sortedBatters.get(0) : null,
            !sortedBowlers.isEmpty() ? sortedBowlers.get(0) : null,
            sortedBatters,
            sortedBowlers,
            lastOver,
            highestOver,
            latestBallDto,
            inningsBalls.size()
        );
    }

    public Map<String, Object> ask(String matchId, String question) {
        MatchFactSheet facts = buildFactSheet(matchId);
        AskResult result = geminiService.answerMatchQuestion(question, facts);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("answer", result.answer());
        response.put("provider", result.provider());
        response.put("snapshotSeq", facts.lastBall() != null ? facts.lastBall().seq() : 0);
        return response;
    }
}

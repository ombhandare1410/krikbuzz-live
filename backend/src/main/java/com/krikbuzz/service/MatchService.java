package com.krikbuzz.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.dto.BallEventDto;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine;
import com.krikbuzz.scoring.CricketScoringEngine.DerivedScorecard;
import com.krikbuzz.scoring.CricketScoringEngine.MatchPulseData;
import com.krikbuzz.simulator.BallSimulatorService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MatchService {

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final CricketScoringEngine scoringEngine;
    private final MatchWebSocketHandler wsHandler;
    private final BallSimulatorService simulatorService;
    private final ObjectMapper objectMapper;

    public MatchService(
        MatchRepository matchRepository,
        InningsRepository inningsRepository,
        BallRepository ballRepository,
        TeamRepository teamRepository,
        PlayerRepository playerRepository,
        CricketScoringEngine scoringEngine,
        MatchWebSocketHandler wsHandler,
        BallSimulatorService simulatorService,
        ObjectMapper objectMapper
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.scoringEngine = scoringEngine;
        this.wsHandler = wsHandler;
        this.simulatorService = simulatorService;
        this.objectMapper = objectMapper;
    }

    public List<Map<String, Object>> listMatches() {
        return matchRepository.findAllByOrderByCreatedAtAsc().stream()
            .map(m -> getMatchDetails(m.getId()))
            .toList();
    }

    public Map<String, Object> getMatchDetails(String matchId) {
        CricketMatch match = matchRepository.findById(matchId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found."));

        Team teamA = teamRepository.findById(match.getTeamAId()).orElseThrow();
        Team teamB = teamRepository.findById(match.getTeamBId()).orElseThrow();

        List<Innings> cycleInnings = inningsRepository
            .findByMatchIdAndCycleNumberOrderByInningsNumberAsc(matchId, match.getCurrentCycle());

        Innings currentInnings = cycleInnings.stream()
            .filter(i -> i.getInningsNumber() == match.getCurrentInnings())
            .findFirst()
            .orElse(null);

        List<Ball> currentInningsBalls = ballRepository
            .findByMatchIdAndCycleNumberAndInningsNumberOrderBySeqAsc(
                matchId, match.getCurrentCycle(), match.getCurrentInnings()
            );
        Ball latestBall = !currentInningsBalls.isEmpty()
            ? currentInningsBalls.get(currentInningsBalls.size() - 1)
            : null;

        Team battingTeam = (currentInnings != null && currentInnings.getBattingTeamId().equals(teamB.getId())) ? teamB : teamA;
        Team bowlingTeam = battingTeam.getId().equals(teamA.getId()) ? teamB : teamA;

        int runs = currentInnings != null ? currentInnings.getTotalRuns() : 0;
        int wickets = currentInnings != null ? currentInnings.getWickets() : 0;
        int legalBalls = currentInnings != null ? currentInnings.getLegalBalls() : 0;
        int extras = currentInnings != null ? currentInnings.getExtras() : 0;
        Integer target = currentInnings != null ? currentInnings.getTarget() : null;

        Integer runsNeeded = target != null ? Math.max(0, target - runs) : null;
        Integer ballsRemaining = target != null ? Math.max(0, (match.getMaxOvers() * 6) - legalBalls) : null;
        Double reqRunRate = (runsNeeded != null && ballsRemaining != null)
            ? scoringEngine.calculateRequiredRunRate(runsNeeded, ballsRemaining)
            : null;

        int completedOvers = legalBalls / 6;
        int currentOver = completedOvers + 1;
        boolean currentOverStarted = currentInningsBalls.stream().anyMatch(b -> b.getOverNumber() == currentOver);
        int candidateOver = currentOverStarted ? currentOver + 1 : currentOver;
        Integer nextPredictableOver = candidateOver <= match.getMaxOvers() ? candidateOver : null;

        List<Player> batPlayers = playerRepository.findByTeamIdOrderByOrderIdxAsc(battingTeam.getId());
        List<Player> bowlPlayers = playerRepository.findByTeamIdOrderByOrderIdxAsc(bowlingTeam.getId());
        MatchPulseData pulse = scoringEngine.computeMatchPulse(currentInningsBalls);
        DerivedScorecard derived = scoringEngine.deriveScorecard(currentInningsBalls);

        Map<String, Object> scoreboard = new LinkedHashMap<>();
        scoreboard.put("innings", match.getCurrentInnings());
        scoreboard.put("battingTeam", battingTeam.getName());
        scoreboard.put("battingCode", battingTeam.getCode());
        scoreboard.put("bowlingTeam", bowlingTeam.getName());
        scoreboard.put("bowlingCode", bowlingTeam.getCode());
        scoreboard.put("runs", runs);
        scoreboard.put("wickets", wickets);
        scoreboard.put("overs", scoringEngine.formatOvers(legalBalls));
        scoreboard.put("legalBalls", legalBalls);
        scoreboard.put("currentOver", currentOver);
        scoreboard.put("nextPredictableOver", nextPredictableOver);
        scoreboard.put("maxOvers", match.getMaxOvers());
        scoreboard.put("runRate", scoringEngine.calculateRunRate(runs, legalBalls));
        scoreboard.put("extras", extras);
        scoreboard.put("target", target);
        scoreboard.put("runsNeeded", runsNeeded);
        scoreboard.put("ballsRemaining", ballsRemaining);
        scoreboard.put("requiredRunRate", reqRunRate);
        scoreboard.put("partnership", derived.currentPartnership());
        scoreboard.put("striker", latestBall != null ? latestBall.getBatterName() : (!batPlayers.isEmpty() ? batPlayers.get(0).getName() : null));
        scoreboard.put("nonStriker", latestBall != null ? latestBall.getNonStrikerName() : (batPlayers.size() > 1 ? batPlayers.get(1).getName() : null));
        scoreboard.put("bowler", latestBall != null ? latestBall.getBowlerName() : (!bowlPlayers.isEmpty() ? bowlPlayers.get(bowlPlayers.size() - 1).getName() : null));

        List<Map<String, Object>> inningsSummaries = cycleInnings.stream()
            .filter(i -> i.getAiSummary() != null && !i.getAiSummary().isBlank())
            .map(i -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("innings", i.getInningsNumber());
                m.put("summary", i.getAiSummary());
                m.put("highlights", parseHighlights(i.getHighlightsJson()));
                return m;
            })
            .toList();

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("id", match.getId());
        response.put("title", match.getTitle());
        response.put("venue", match.getVenue());
        response.put("format", match.getFormat());
        response.put("maxOvers", match.getMaxOvers());
        response.put("status", match.getStatus().name());
        response.put("currentCycle", match.getCurrentCycle());
        response.put("currentInnings", match.getCurrentInnings());
        response.put("lastSeq", match.getLastSeq());
        response.put("resultText", match.getResultText());
        response.put("teamA", Map.of("id", teamA.getId(), "code", teamA.getCode(), "name", teamA.getName(), "color", teamA.getColor()));
        response.put("teamB", Map.of("id", teamB.getId(), "code", teamB.getCode(), "name", teamB.getName(), "color", teamB.getColor()));
        response.put("scoreboard", scoreboard);
        response.put("pulse", pulse);
        response.put("inningsSummaries", inningsSummaries);
        return response;
    }

    public Map<String, Object> getMatchState(String matchId) {
        Map<String, Object> details = getMatchDetails(matchId);
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("matchId", details.get("id"));
        state.put("status", details.get("status"));
        state.put("currentCycle", details.get("currentCycle"));
        state.put("currentInnings", details.get("currentInnings"));
        state.put("lastSeq", details.get("lastSeq"));
        state.put("resultText", details.get("resultText"));
        state.put("scoreboard", details.get("scoreboard"));
        state.put("pulse", details.get("pulse"));
        state.put("simulator", simulatorService.getStatus());
        state.put("connectedFans", wsHandler.getConnectedCount(matchId));
        return state;
    }

    public Map<String, Object> getMatchScorecard(String matchId) {
        CricketMatch match = matchRepository.findById(matchId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found."));

        List<Innings> inningsList = inningsRepository
            .findByMatchIdAndCycleNumberOrderByInningsNumberAsc(matchId, match.getCurrentCycle());

        List<Map<String, Object>> inningsCards = new ArrayList<>();
        for (Innings inn : inningsList) {
            Team batTeam = teamRepository.findById(inn.getBattingTeamId()).orElseThrow();
            List<Ball> balls = ballRepository
                .findByMatchIdAndCycleNumberAndInningsNumberOrderBySeqAsc(matchId, match.getCurrentCycle(), inn.getInningsNumber());
            DerivedScorecard derived = scoringEngine.deriveScorecard(balls);

            Map<String, Object> card = new LinkedHashMap<>();
            card.put("inningsNumber", inn.getInningsNumber());
            card.put("battingTeam", batTeam.getName());
            card.put("battingCode", batTeam.getCode());
            card.put("totalRuns", inn.getTotalRuns());
            card.put("wickets", inn.getWickets());
            card.put("overs", scoringEngine.formatOvers(inn.getLegalBalls()));
            card.put("legalBalls", inn.getLegalBalls());
            card.put("runRate", scoringEngine.calculateRunRate(inn.getTotalRuns(), inn.getLegalBalls()));
            card.put("target", inn.getTarget());
            card.put("isCompleted", inn.isCompleted());
            card.put("aiSummary", inn.getAiSummary());
            card.put("highlights", parseHighlights(inn.getHighlightsJson()));
            card.put("batters", derived.batters());
            card.put("bowlers", derived.bowlers());
            card.put("extras", derived.extras());
            card.put("currentPartnership", derived.currentPartnership());
            card.put("oversSummary", derived.overs());
            inningsCards.add(card);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("matchId", match.getId());
        result.put("title", match.getTitle());
        result.put("currentCycle", match.getCurrentCycle());
        result.put("currentInnings", match.getCurrentInnings());
        result.put("lastSeq", match.getLastSeq());
        result.put("innings", inningsCards);
        return result;
    }

    public List<BallEventDto> getBallsSince(String matchId, int sinceSeq, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found.");
        }
        int safeSince = Math.max(0, sinceSeq);
        int safeLimit = Math.min(1000, Math.max(1, limit));

        List<Ball> rows = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, safeSince);
        return rows.stream().limit(safeLimit).map(wsHandler::toBallEventDto).toList();
    }

    private List<String> parseHighlights(String json) {
        if (json == null || json.isBlank()) return List.of();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception ex) {
            return List.of();
        }
    }
}

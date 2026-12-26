package com.krikbuzz.simulator;

import com.krikbuzz.dto.BallEventDto;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine;
import com.krikbuzz.scoring.CricketScoringEngine.AppliedDelivery;
import com.krikbuzz.scoring.CricketScoringEngine.DeliveryInput;
import com.krikbuzz.scoring.CricketScoringEngine.InningsState;
import com.krikbuzz.service.AsyncAiService;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicBoolean;

@Service
public class BallSimulatorService {

    private static final Logger log = LoggerFactory.getLogger(BallSimulatorService.class);
    private static final List<String> WICKET_TYPES = List.of(
        "Bowled", "Caught", "LBW", "Caught Behind", "Run Out", "Stumped"
    );

    public record SimulationResult(BallEventDto ball, boolean overCompleted, boolean inningsCompleted) {}
    private record CommittedBallOutcome(String ballId, BallEventDto ball, boolean overCompleted, boolean inningsCompleted) {}

    private static class CreaseCursor {
        int strikerIdx;
        int nonStrikerIdx;
        int nextBatterIdx;

        CreaseCursor(int strikerIdx, int nonStrikerIdx, int nextBatterIdx) {
            this.strikerIdx = strikerIdx;
            this.nonStrikerIdx = nonStrikerIdx;
            this.nextBatterIdx = nextBatterIdx;
        }
    }

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final CricketScoringEngine scoringEngine;
    private final MatchWebSocketHandler wsHandler;
    private final PredictionService predictionService;
    private final AsyncAiService asyncAiService;
    private final TransactionTemplate transactionTemplate;

    private final AtomicBoolean running;
    private final long intervalMs;
    private volatile Instant lastTickAt;
    private final ConcurrentHashMap<String, CreaseCursor> cursors = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Object> matchLocks = new ConcurrentHashMap<>();

    public BallSimulatorService(
        MatchRepository matchRepository,
        InningsRepository inningsRepository,
        BallRepository ballRepository,
        TeamRepository teamRepository,
        PlayerRepository playerRepository,
        CricketScoringEngine scoringEngine,
        MatchWebSocketHandler wsHandler,
        PredictionService predictionService,
        AsyncAiService asyncAiService,
        TransactionTemplate transactionTemplate,
        @Value("${krikbuzz.simulator.enabled:true}") boolean enabledByDefault,
        @Value("${krikbuzz.simulator.interval-ms:2500}") long intervalMs
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.scoringEngine = scoringEngine;
        this.wsHandler = wsHandler;
        this.predictionService = predictionService;
        this.asyncAiService = asyncAiService;
        this.transactionTemplate = transactionTemplate;
        this.running = new AtomicBoolean(enabledByDefault);
        this.intervalMs = Math.max(500, Math.min(2900, intervalMs));
    }

    @Scheduled(fixedDelayString = "${krikbuzz.simulator.interval-ms:2500}", initialDelay = 1200)
    public void scheduledDemoTick() {
        if (!running.get()) return;
        try {
            if (matchRepository.existsById("demo")) {
                simulateSingleBall("demo");
                lastTickAt = Instant.now();
            }
        } catch (Exception ex) {
            log.error("Demo simulator tick failed", ex);
        }
    }

    public void pause() { running.set(false); }
    public void resume() { running.set(true); }

    public Map<String, Object> getStatus() {
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("running", running.get());
        status.put("intervalMs", intervalMs);
        status.put("lastTickAt", lastTickAt != null ? lastTickAt.toString() : null);
        return status;
    }

    public DeliveryInput rollRealisticDelivery() {
        double r = ThreadLocalRandom.current().nextDouble(100.0);
        if (r < 30.0) return new DeliveryInput(0, 0, ExtraType.NONE, false, null);
        if (r < 61.0) return new DeliveryInput(1, 0, ExtraType.NONE, false, null);
        if (r < 72.0) return new DeliveryInput(2, 0, ExtraType.NONE, false, null);
        if (r < 74.0) return new DeliveryInput(3, 0, ExtraType.NONE, false, null);
        if (r < 85.0) return new DeliveryInput(4, 0, ExtraType.NONE, false, null);
        if (r < 90.0) return new DeliveryInput(6, 0, ExtraType.NONE, false, null);
        if (r < 93.0) return new DeliveryInput(0, 1, ExtraType.WIDE, false, null);
        if (r < 94.5) {
            double nbRoll = ThreadLocalRandom.current().nextDouble();
            int nbBatRuns = nbRoll < 0.35 ? 4 : (nbRoll < 0.70 ? 1 : 0);
            return new DeliveryInput(nbBatRuns, 1, ExtraType.NO_BALL, false, null);
        }
        if (r < 96.0) {
            ExtraType type = ThreadLocalRandom.current().nextBoolean() ? ExtraType.BYE : ExtraType.LEG_BYE;
            return new DeliveryInput(0, 1, type, false, null);
        }
        String wt = WICKET_TYPES.get(ThreadLocalRandom.current().nextInt(WICKET_TYPES.size()));
        return new DeliveryInput(0, 0, ExtraType.NONE, true, wt);
    }

    public SimulationResult simulateSingleBall(String matchId) {
        return simulateSingleBall(matchId, null);
    }

    public SimulationResult simulateSingleBall(String matchId, DeliveryInput forcedDelivery) {
        Object lock = matchLocks.computeIfAbsent(matchId, k -> new Object());

        synchronized (lock) {
            CommittedBallOutcome committed = transactionTemplate.execute(status -> {
                CricketMatch match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found."));

                Innings currentInnings = inningsRepository
                    .findByMatchIdAndCycleNumberAndInningsNumber(matchId, match.getCurrentCycle(), match.getCurrentInnings())
                    .orElse(null);

                if (currentInnings == null || currentInnings.isCompleted()) {
                    currentInnings = transitionInningsOrCycle(match);
                }

                Team battingTeam = teamRepository.findById(currentInnings.getBattingTeamId()).orElseThrow();
                Team bowlingTeam = teamRepository.findById(currentInnings.getBowlingTeamId()).orElseThrow();
                List<Player> battingSquad = playerRepository.findByTeamIdOrderByOrderIdxAsc(battingTeam.getId());
                List<Player> bowlingSquad = playerRepository.findByTeamIdOrderByOrderIdxAsc(bowlingTeam.getId());

                String cursorKey = matchId + ":" + match.getCurrentCycle() + ":" + match.getCurrentInnings();

final int currentWickets = currentInnings.getWickets();

CreaseCursor cursor = cursors.computeIfAbsent(cursorKey, k -> {
    int w = currentWickets;
    int n = battingSquad.size();

    return new CreaseCursor(
        Math.min(w, n - 1),
        Math.min(w + 1, n - 1),
        Math.min(w + 2, n)
    );
});
                Player striker = battingSquad.get(Math.min(cursor.strikerIdx, battingSquad.size() - 1));
                Player nonStriker = battingSquad.get(Math.min(cursor.nonStrikerIdx, battingSquad.size() - 1));

                int bowlerStart = Math.max(0, bowlingSquad.size() - 5);
                List<Player> bowlers = bowlingSquad.subList(bowlerStart, bowlingSquad.size());
                int overIndex = currentInnings.getLegalBalls() / 6;
                Player bowler = bowlers.get(overIndex % bowlers.size());

                DeliveryInput delivery = forcedDelivery != null ? forcedDelivery : rollRealisticDelivery();
                AppliedDelivery applied = scoringEngine.applyDelivery(
                    new InningsState(
                        currentInnings.getTotalRuns(),
                        currentInnings.getWickets(),
                        currentInnings.getLegalBalls(),
                        currentInnings.getExtras(),
                        match.getMaxOvers(),
                        currentInnings.getTarget()
                    ),
                    delivery
                );

                int nextSeq = match.getLastSeq() + 1;
                match.setLastSeq(nextSeq);
                match.setStatus(MatchStatus.LIVE);

                if (applied.inningsCompleted() && match.getCurrentInnings() == 2 && currentInnings.getTarget() != null) {
                    int target = currentInnings.getTarget();
                    if (applied.teamRuns() >= target) {
                        int wicketsLeft = Math.max(1, 10 - applied.teamWickets());
                        match.setResultText(battingTeam.getName() + " won by " + wicketsLeft + " wicket(s)");
                    } else if (applied.teamRuns() == target - 1) {
                        match.setResultText("Match Tied!");
                    } else {
                        int margin = target - 1 - applied.teamRuns();
                        match.setResultText(bowlingTeam.getName() + " won by " + margin + " run(s)");
                    }
                }
                matchRepository.save(match);

                Ball ball = new Ball();
                ball.setMatchId(matchId);
                ball.setCycleNumber(match.getCurrentCycle());
                ball.setSeq(nextSeq);
                ball.setInningsNumber(match.getCurrentInnings());
                ball.setOverNumber(applied.overNumber());
                ball.setBallNumber(applied.ballNumber());
                ball.setLegal(applied.legal());
                ball.setRuns(applied.totalDeliveryRuns());
                ball.setBatsmanRuns(applied.batsmanRuns());
                ball.setExtraRuns(applied.extraRuns());
                ball.setExtraType(applied.extraType());
                ball.setWicket(applied.wicket());
                ball.setWicketType(applied.wicketType());
                ball.setDismissedName(applied.wicket() ? striker.getName() : null);
                ball.setBatterName(striker.getName());
                ball.setNonStrikerName(nonStriker.getName());
                ball.setBowlerName(bowler.getName());
                ball.setBattingTeam(battingTeam.getName());
                ball.setBowlingTeam(bowlingTeam.getName());
                ball.setTeamRuns(applied.teamRuns());
                ball.setTeamWickets(applied.teamWickets());
                ball.setTeamLegalBalls(applied.teamLegalBalls());
                Ball savedBall = ballRepository.save(ball);

                currentInnings.setTotalRuns(applied.teamRuns());
                currentInnings.setWickets(applied.teamWickets());
                currentInnings.setLegalBalls(applied.teamLegalBalls());
                currentInnings.setExtras(applied.teamExtras());
                currentInnings.setCompleted(applied.inningsCompleted());
                inningsRepository.save(currentInnings);

                if (applied.wicket()) {
                    if (cursor.nextBatterIdx < battingSquad.size()) {
                        cursor.strikerIdx = cursor.nextBatterIdx;
                        cursor.nextBatterIdx++;
                    }
                    if (applied.overCompleted()) {
                        swapStrike(cursor);
                    }
                } else if (applied.shouldRotateStrike()) {
                    swapStrike(cursor);
                }

                return new CommittedBallOutcome(
                    savedBall.getId(),
                    wsHandler.toBallEventDto(savedBall),
                    applied.overCompleted(),
                    applied.inningsCompleted()
                );
            });

            if (committed == null) {
                throw new IllegalStateException("Ball transaction returned null.");
            }

            wsHandler.broadcastBall(matchId, committed.ball());

            if (committed.overCompleted() || committed.inningsCompleted()) {
                try {
                    predictionService.scoreOverPredictions(
                        matchId,
                        committed.ball().cycleNumber(),
                        committed.ball().innings(),
                        committed.ball().over()
                    );
                } catch (Exception ex) {
                    log.error("Failed to score predictions for match={} over={}", matchId, committed.ball().over(), ex);
                }
            }

            asyncAiService.generateAndBroadcastCommentaryAsync(committed.ballId(), committed.ball());

            if (committed.inningsCompleted()) {
                asyncAiService.generateAndBroadcastInningsSummaryAsync(
                    matchId,
                    committed.ball().cycleNumber(),
                    committed.ball().innings()
                );
            }

            return new SimulationResult(committed.ball(), committed.overCompleted(), committed.inningsCompleted());
        }
    }

    private Innings transitionInningsOrCycle(CricketMatch match) {
        if (match.getCurrentInnings() == 1) {
            Innings innings1 = inningsRepository
                .findByMatchIdAndCycleNumberAndInningsNumber(match.getId(), match.getCurrentCycle(), 1)
                .orElse(null);
            int target = (innings1 != null ? innings1.getTotalRuns() : 0) + 1;

            match.setCurrentInnings(2);
            match.setResultText(null);
            matchRepository.save(match);
            cursors.remove(match.getId() + ":" + match.getCurrentCycle() + ":1");

            return inningsRepository
                .findByMatchIdAndCycleNumberAndInningsNumber(match.getId(), match.getCurrentCycle(), 2)
                .orElseGet(() -> {
                    Innings inn2 = new Innings();
                    inn2.setMatchId(match.getId());
                    inn2.setCycleNumber(match.getCurrentCycle());
                    inn2.setInningsNumber(2);
                    inn2.setBattingTeamId(innings1 != null ? innings1.getBowlingTeamId() : match.getTeamBId());
                    inn2.setBowlingTeamId(innings1 != null ? innings1.getBattingTeamId() : match.getTeamAId());
                    inn2.setTarget(target);
                    return inningsRepository.save(inn2);
                });
        }

        int nextCycle = match.getCurrentCycle() + 1;
        cursors.remove(match.getId() + ":" + match.getCurrentCycle() + ":2");

        match.setCurrentCycle(nextCycle);
        match.setCurrentInnings(1);
        match.setStatus(MatchStatus.LIVE);
        match.setResultText(null);
        matchRepository.save(match);

        String battingFirst = (nextCycle % 2 == 1) ? match.getTeamAId() : match.getTeamBId();
        String bowlingFirst = battingFirst.equals(match.getTeamAId()) ? match.getTeamBId() : match.getTeamAId();

        Innings freshInnings = new Innings();
        freshInnings.setMatchId(match.getId());
        freshInnings.setCycleNumber(nextCycle);
        freshInnings.setInningsNumber(1);
        freshInnings.setBattingTeamId(battingFirst);
        freshInnings.setBowlingTeamId(bowlingFirst);
        return inningsRepository.save(freshInnings);
    }

    private void swapStrike(CreaseCursor cursor) {
        int tmp = cursor.strikerIdx;
        cursor.strikerIdx = cursor.nonStrikerIdx;
        cursor.nonStrikerIdx = tmp;
    }
}

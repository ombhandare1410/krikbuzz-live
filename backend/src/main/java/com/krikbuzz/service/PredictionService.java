package com.krikbuzz.service;

import com.krikbuzz.dto.LeaderboardEntryDto;
import com.krikbuzz.dto.PredictionRequest;
import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class PredictionService {

    private static final List<String> BUCKET_ORDER = List.of("0-5", "6-10", "11+");

    public record BucketScoreOutcome(int points, String actualBucket, boolean exact) {}
    public record OverScoringResult(int scoredCount, int actualRuns, String actualBucket) {}

    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionScoreRepository predictionScoreRepository;
    private final UserRepository userRepository;
    private final MatchWebSocketHandler wsHandler;

    public PredictionService(
        MatchRepository matchRepository,
        InningsRepository inningsRepository,
        BallRepository ballRepository,
        PredictionRepository predictionRepository,
        PredictionScoreRepository predictionScoreRepository,
        UserRepository userRepository,
        MatchWebSocketHandler wsHandler
    ) {
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.predictionRepository = predictionRepository;
        this.predictionScoreRepository = predictionScoreRepository;
        this.userRepository = userRepository;
        this.wsHandler = wsHandler;
    }

    public String getBucketForRuns(int runs) {
        if (runs <= 5) return "0-5";
        if (runs <= 10) return "6-10";
        return "11+";
    }

    public BucketScoreOutcome scorePredictionBucket(String predictedBucket, int actualRuns) {
        String actualBucket = getBucketForRuns(actualRuns);
        int predIdx = BUCKET_ORDER.indexOf(predictedBucket);
        int actualIdx = BUCKET_ORDER.indexOf(actualBucket);
        if (predIdx < 0) {
            return new BucketScoreOutcome(0, actualBucket, false);
        }
        int diff = Math.abs(predIdx - actualIdx);
        if (diff == 0) return new BucketScoreOutcome(10, actualBucket, true);
        if (diff == 1) return new BucketScoreOutcome(3, actualBucket, false);
        return new BucketScoreOutcome(0, actualBucket, false);
    }

    @Transactional
    public Map<String, Object> submitPrediction(String userId, String matchId, PredictionRequest request) {
        CricketMatch match = matchRepository.findById(matchId)
            .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found."));

        int innings = request.innings();
        int over = request.over();
        String bucket = request.bucket().trim();

        if (!BUCKET_ORDER.contains(bucket)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Bucket must be '0-5', '6-10', or '11+'.");
        }
        if (over < 1 || over > match.getMaxOvers()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Over must be between 1 and " + match.getMaxOvers() + ".");
        }
        if (innings < match.getCurrentInnings()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Predictions are locked: Innings " + innings + " has finished.");
        }

        if (innings == match.getCurrentInnings()) {
            boolean overStarted = ballRepository.existsByMatchIdAndCycleNumberAndInningsNumberAndOverNumber(
                matchId, match.getCurrentCycle(), innings, over
            );
            if (overStarted) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Predictions are locked: Over " + over + " has already started.");
            }

            Innings currentInnings = inningsRepository
                .findByMatchIdAndCycleNumberAndInningsNumber(matchId, match.getCurrentCycle(), innings)
                .orElse(null);
            int completedOvers = currentInnings != null ? (currentInnings.getLegalBalls() / 6) : 0;
            if (over <= completedOvers) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "Predictions are locked: Over " + over + " is already completed.");
            }
        }

        if (predictionRepository.existsByUserIdAndMatchIdAndCycleNumberAndInningsNumberAndOverNumber(
            userId, matchId, match.getCurrentCycle(), innings, over
        )) {
            throw new ApiException(HttpStatus.CONFLICT, "You have already submitted a prediction for this over.");
        }

        Prediction pred = new Prediction();
        pred.setUserId(userId);
        pred.setMatchId(matchId);
        pred.setCycleNumber(match.getCurrentCycle());
        pred.setInningsNumber(innings);
        pred.setOverNumber(over);
        pred.setBucket(bucket);

        try {
            Prediction saved = predictionRepository.saveAndFlush(pred);
            return toPredictionMap(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "You have already submitted a prediction for this over.");
        }
    }

    public List<Map<String, Object>> getUserPredictions(String matchId, String userId) {
        return predictionRepository.findTop40ByMatchIdAndUserIdOrderByCreatedAtDesc(matchId, userId)
            .stream()
            .map(this::toPredictionMap)
            .toList();
    }

    @Transactional
    public OverScoringResult scoreOverPredictions(String matchId, int cycleNumber, int inningsNumber, int overNumber) {
        List<Ball> overBalls = ballRepository.findByMatchIdAndCycleNumberAndInningsNumberAndOverNumberOrderBySeqAsc(
            matchId, cycleNumber, inningsNumber, overNumber
        );
        int actualRuns = overBalls.stream().mapToInt(Ball::getRuns).sum();
        String actualBucket = getBucketForRuns(actualRuns);

        List<Prediction> pending = predictionRepository
            .findByMatchIdAndCycleNumberAndInningsNumberAndOverNumberAndScoredFalse(
                matchId, cycleNumber, inningsNumber, overNumber
            );

        if (pending.isEmpty()) {
            return new OverScoringResult(0, actualRuns, actualBucket);
        }

        for (Prediction pred : pending) {
            BucketScoreOutcome outcome = scorePredictionBucket(pred.getBucket(), actualRuns);
            pred.setScored(true);
            pred.setActualRuns(actualRuns);
            pred.setPoints(outcome.points());
            predictionRepository.save(pred);

            PredictionScore scoreRow = predictionScoreRepository.findByPredictionId(pred.getId())
                .orElseGet(PredictionScore::new);
            scoreRow.setPredictionId(pred.getId());
            scoreRow.setUserId(pred.getUserId());
            scoreRow.setMatchId(matchId);
            scoreRow.setCycleNumber(cycleNumber);
            scoreRow.setInningsNumber(inningsNumber);
            scoreRow.setOverNumber(overNumber);
            scoreRow.setActualRuns(actualRuns);
            scoreRow.setActualBucket(outcome.actualBucket());
            scoreRow.setPointsAwarded(outcome.points());
            scoreRow.setExact(outcome.exact());
            predictionScoreRepository.save(scoreRow);
        }

        List<LeaderboardEntryDto> leaderboard = getMatchLeaderboard(matchId);
        Map<String, Object> wsEvent = new LinkedHashMap<>();
        wsEvent.put("type", "leaderboard");
        wsEvent.put("matchId", matchId);
        wsEvent.put("scoredOver", Map.of(
            "innings", inningsNumber,
            "over", overNumber,
            "actualRuns", actualRuns,
            "actualBucket", actualBucket
        ));
        wsEvent.put("leaderboard", leaderboard);
        wsHandler.broadcastEvent(matchId, wsEvent);

        return new OverScoringResult(pending.size(), actualRuns, actualBucket);
    }

    public List<LeaderboardEntryDto> getMatchLeaderboard(String matchId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found.");
        }

        List<PredictionScore> scores = predictionScoreRepository.findByMatchIdOrderByCreatedAtAsc(matchId);
        if (scores.isEmpty()) {
            return List.of();
        }

        Set<String> userIds = scores.stream().map(PredictionScore::getUserId).collect(Collectors.toSet());
        Map<String, String> userNames = userRepository.findAllById(userIds).stream()
            .collect(Collectors.toMap(User::getId, User::getName));

        Map<String, MutableEntry> byUser = new LinkedHashMap<>();
        for (PredictionScore s : scores) {
            MutableEntry entry = byUser.computeIfAbsent(
                s.getUserId(),
                uid -> new MutableEntry(uid, userNames.getOrDefault(uid, "Fan"))
            );
            entry.totalPoints += s.getPointsAwarded();
            entry.totalPredictions++;
            if (s.isExact()) {
                entry.correctPredictions++;
                entry.streak++;
            } else if (s.getPointsAwarded() == 0) {
                entry.streak = 0;
            }
            entry.recentPoints.add(s.getPointsAwarded());
            if (entry.recentPoints.size() > 5) {
                entry.recentPoints.remove(0);
            }
        }

        List<MutableEntry> sorted = new ArrayList<>(byUser.values());
        sorted.sort(
            Comparator.comparingInt((MutableEntry e) -> e.totalPoints).reversed()
                .thenComparing(Comparator.comparingInt((MutableEntry e) -> e.correctPredictions).reversed())
                .thenComparing(e -> e.name)
        );

        List<LeaderboardEntryDto> result = new ArrayList<>(sorted.size());
        for (int i = 0; i < sorted.size(); i++) {
            MutableEntry e = sorted.get(i);
            double accuracy = e.totalPredictions > 0
                ? BigDecimal.valueOf((e.correctPredictions * 100.0) / e.totalPredictions)
                    .setScale(1, RoundingMode.HALF_UP)
                    .doubleValue()
                : 0.0;
            result.add(new LeaderboardEntryDto(
                i + 1,
                e.userId,
                e.name,
                e.totalPoints,
                e.correctPredictions,
                e.totalPredictions,
                accuracy,
                e.streak,
                List.copyOf(e.recentPoints)
            ));
        }
        return result;
    }

    private Map<String, Object> toPredictionMap(Prediction p) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", p.getId());
        map.put("matchId", p.getMatchId());
        map.put("cycleNumber", p.getCycleNumber());
        map.put("innings", p.getInningsNumber());
        map.put("over", p.getOverNumber());
        map.put("bucket", p.getBucket());
        map.put("scored", p.isScored());
        map.put("actualRuns", p.getActualRuns());
        map.put("points", p.getPoints());
        map.put("createdAt", p.getCreatedAt() != null ? p.getCreatedAt().toString() : null);
        return map;
    }

    private static class MutableEntry {
        final String userId;
        final String name;
        int totalPoints;
        int correctPredictions;
        int totalPredictions;
        int streak;
        final List<Integer> recentPoints = new ArrayList<>();

        MutableEntry(String userId, String name) {
            this.userId = userId;
            this.name = name;
        }
    }
}

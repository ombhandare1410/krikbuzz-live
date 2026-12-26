package com.krikbuzz.scoring;

import com.krikbuzz.model.Ball;
import com.krikbuzz.model.ExtraType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

@Component
public class CricketScoringEngine {

    public record DeliveryInput(
        int batsmanRuns,
        int extraRuns,
        ExtraType extraType,
        boolean wicket,
        String wicketType
    ) {}

    public record InningsState(
        int runs,
        int wickets,
        int legalBalls,
        int extras,
        int maxOvers,
        Integer target
    ) {}

    public record AppliedDelivery(
        int overNumber,
        int ballNumber,
        boolean legal,
        int totalDeliveryRuns,
        int batsmanRuns,
        int extraRuns,
        ExtraType extraType,
        boolean wicket,
        String wicketType,
        int teamRuns,
        int teamWickets,
        int teamLegalBalls,
        int teamExtras,
        String oversDisplay,
        double runRate,
        boolean overCompleted,
        boolean inningsCompleted,
        boolean shouldRotateStrike
    ) {}

    public record BatterStats(
        String name,
        int runs,
        int balls,
        int fours,
        int sixes,
        double strikeRate,
        boolean isOut,
        String dismissal
    ) {}

    public record BowlerStats(
        String name,
        int legalBalls,
        String overs,
        int runsConceded,
        int wickets,
        double economy,
        int wides,
        int noBalls
    ) {}

    public record OverSummary(
        int innings,
        int over,
        int runs,
        int wickets,
        int legalBalls,
        boolean complete,
        List<String> balls
    ) {}

    public record DerivedScorecard(
        List<BatterStats> batters,
        List<BowlerStats> bowlers,
        Map<String, Integer> extras,
        Map<String, Integer> currentPartnership,
        List<OverSummary> overs
    ) {}

    /**
     * Wide and No-Ball are NOT legal deliveries.
     * Normal balls, Byes, and Leg-Byes ARE legal deliveries.
     */
    public boolean isLegalDelivery(ExtraType extraType) {
        return extraType != ExtraType.WIDE && extraType != ExtraType.NO_BALL;
    }

    /**
     * Converts cumulative legal balls into cricket overs notation (e.g. 14 -> "2.2", 18 -> "3.0").
     */
    public String formatOvers(int legalBalls) {
        int safe = Math.max(0, legalBalls);
        return (safe / 6) + "." + (safe % 6);
    }

    public double calculateRunRate(int runs, int legalBalls) {
        if (legalBalls <= 0) return 0.0;
        return round2((runs * 6.0) / legalBalls);
    }

    public Double calculateRequiredRunRate(int runsNeeded, int ballsRemaining) {
        if (runsNeeded <= 0) return 0.0;
        if (ballsRemaining <= 0) return null;
        return round2((runsNeeded * 6.0) / ballsRemaining);
    }

    public boolean isInningsComplete(int wickets, int legalBalls, int maxOvers, int runs, Integer target) {
        if (wickets >= 10) return true;
        if (legalBalls >= maxOvers * 6) return true;
        return target != null && runs >= target;
    }

    /**
     * Applies one delivery to the current innings state, keeping legal balls strictly
     * separate from match-wide sequence numbers (`seq`).
     */
    public AppliedDelivery applyDelivery(InningsState state, DeliveryInput delivery) {
        ExtraType extraType = delivery.extraType() == null ? ExtraType.NONE : delivery.extraType();
        boolean legal = isLegalDelivery(extraType);
        int overNumber = (state.legalBalls() / 6) + 1;

        int newLegalBalls = legal ? state.legalBalls() + 1 : state.legalBalls();
        int ballNumber = legal ? ((newLegalBalls - 1) % 6) + 1 : (state.legalBalls() % 6) + 1;
        boolean overCompleted = legal && (newLegalBalls % 6 == 0);

        int totalDeliveryRuns = delivery.batsmanRuns() + delivery.extraRuns();
        int newTeamRuns = state.runs() + totalDeliveryRuns;
        int newExtras = state.extras() + delivery.extraRuns();
        int newWickets = state.wickets() + (delivery.wicket() ? 1 : 0);

        boolean inningsCompleted = isInningsComplete(
            newWickets, newLegalBalls, state.maxOvers(), newTeamRuns, state.target()
        );

        int runningRuns = (extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE)
            ? delivery.extraRuns()
            : delivery.batsmanRuns();
        boolean oddRunSwap = !delivery.wicket() && (runningRuns % 2 == 1);
        boolean shouldRotateStrike = oddRunSwap != overCompleted;

        return new AppliedDelivery(
            overNumber,
            ballNumber,
            legal,
            totalDeliveryRuns,
            delivery.batsmanRuns(),
            delivery.extraRuns(),
            extraType,
            delivery.wicket(),
            delivery.wicket() ? (delivery.wicketType() != null ? delivery.wicketType() : "Out") : null,
            newTeamRuns,
            newWickets,
            newLegalBalls,
            newExtras,
            formatOvers(newLegalBalls),
            calculateRunRate(newTeamRuns, newLegalBalls),
            overCompleted,
            inningsCompleted,
            shouldRotateStrike
        );
    }

    public String formatBallBadge(Ball b) {
        if (b.isWicket()) return "W";
        return switch (b.getExtraType()) {
            case WIDE -> b.getRuns() > 1 ? b.getRuns() + "Wd" : "Wd";
            case NO_BALL -> b.getRuns() > 1 ? b.getRuns() + "Nb" : "Nb";
            case BYE -> b.getRuns() + "B";
            case LEG_BYE -> b.getRuns() + "Lb";
            case NONE -> String.valueOf(b.getRuns());
        };
    }

    public DerivedScorecard deriveScorecard(List<Ball> balls) {
        Map<String, MutableBatter> batterMap = new LinkedHashMap<>();
        Map<String, MutableBowler> bowlerMap = new LinkedHashMap<>();
        Map<String, MutableOver> overMap = new LinkedHashMap<>();

        int totalExtras = 0, wides = 0, noBalls = 0, byes = 0, legByes = 0;
        int partnershipRuns = 0, partnershipBalls = 0;

        for (Ball b : balls) {
            MutableBatter batter = batterMap.computeIfAbsent(b.getBatterName(), MutableBatter::new);
            batterMap.computeIfAbsent(b.getNonStrikerName(), MutableBatter::new);
            MutableBowler bowler = bowlerMap.computeIfAbsent(b.getBowlerName(), MutableBowler::new);

            // Wides do not count as balls faced; no-balls do
            if (b.getExtraType() != ExtraType.WIDE) {
                batter.balls++;
            }
            batter.runs += b.getBatsmanRuns();
            if (b.getBatsmanRuns() == 4) batter.fours++;
            if (b.getBatsmanRuns() == 6) batter.sixes++;

            if (b.isLegal()) bowler.legalBalls++;
            if (b.getExtraType() == ExtraType.WIDE) {
                bowler.wides++;
                bowler.runsConceded += b.getRuns();
            } else if (b.getExtraType() == ExtraType.NO_BALL) {
                bowler.noBalls++;
                bowler.runsConceded += b.getRuns();
            } else if (b.getExtraType() == ExtraType.NONE) {
                bowler.runsConceded += b.getRuns();
            }

            if (b.isWicket()) {
                String victimName = b.getDismissedName() != null ? b.getDismissedName() : b.getBatterName();
                MutableBatter victim = batterMap.computeIfAbsent(victimName, MutableBatter::new);
                victim.isOut = true;
                String wt = b.getWicketType() != null ? b.getWicketType() : "Out";
                victim.dismissal = "Run Out".equalsIgnoreCase(wt)
                    ? "run out"
                    : wt.toLowerCase() + " b " + b.getBowlerName();
                if (!"Run Out".equalsIgnoreCase(wt)) {
                    bowler.wickets++;
                }
                partnershipRuns = 0;
                partnershipBalls = 0;
            } else {
                partnershipRuns += b.getRuns();
                if (b.isLegal()) partnershipBalls++;
            }

            if (b.getExtraRuns() > 0) {
                totalExtras += b.getExtraRuns();
                switch (b.getExtraType()) {
                    case WIDE -> wides += b.getExtraRuns();
                    case NO_BALL -> noBalls += b.getExtraRuns();
                    case BYE -> byes += b.getExtraRuns();
                    case LEG_BYE -> legByes += b.getExtraRuns();
                    case NONE -> {}
                }
            }

            String overKey = b.getInningsNumber() + "-" + b.getOverNumber();
            MutableOver ov = overMap.computeIfAbsent(
                overKey, k -> new MutableOver(b.getInningsNumber(), b.getOverNumber())
            );
            ov.runs += b.getRuns();
            if (b.isWicket()) ov.wickets++;
            if (b.isLegal()) ov.legalBalls++;
            ov.balls.add(formatBallBadge(b));
        }

        List<BatterStats> batters = batterMap.values().stream()
            .map(mb -> new BatterStats(
                mb.name, mb.runs, mb.balls, mb.fours, mb.sixes,
                mb.balls > 0 ? round1((mb.runs * 100.0) / mb.balls) : 0.0,
                mb.isOut, mb.dismissal
            ))
            .toList();

        List<BowlerStats> bowlers = bowlerMap.values().stream()
            .map(bw -> new BowlerStats(
                bw.name, bw.legalBalls, formatOvers(bw.legalBalls),
                bw.runsConceded, bw.wickets,
                calculateRunRate(bw.runsConceded, bw.legalBalls),
                bw.wides, bw.noBalls
            ))
            .toList();

        List<OverSummary> overs = overMap.values().stream()
            .map(ov -> new OverSummary(
                ov.innings, ov.over, ov.runs, ov.wickets, ov.legalBalls, ov.legalBalls >= 6, List.copyOf(ov.balls)
            ))
            .toList();

        Map<String, Integer> extrasMap = new LinkedHashMap<>();
        extrasMap.put("total", totalExtras);
        extrasMap.put("wides", wides);
        extrasMap.put("noBalls", noBalls);
        extrasMap.put("byes", byes);
        extrasMap.put("legByes", legByes);

        return new DerivedScorecard(
            batters,
            bowlers,
            extrasMap,
            Map.of("runs", partnershipRuns, "balls", partnershipBalls),
            overs
        );
    }


    public record RecentBallPulse(
        int seq,
        String overBall,
        String label,
        int runs,
        boolean wicket,
        boolean boundary,
        String extraType
    ) {}

    public record MatchPulseData(
        int momentumScore,
        String momentumLabel,
        double recentRunRate,
        double overallRunRate,
        int recentRuns,
        int recentWickets,
        int recentBoundaries,
        List<RecentBallPulse> recentBalls,
        List<OverSummary> overTimeline
    ) {}

    public MatchPulseData computeMatchPulse(List<Ball> inningsBalls) {
        int total = inningsBalls.size();
        int fromIdx = Math.max(0, total - 12);
        List<Ball> recentWindow = inningsBalls.subList(fromIdx, total);

        Ball lastBall = total > 0 ? inningsBalls.get(total - 1) : null;
        double overallRunRate = lastBall != null
            ? calculateRunRate(lastBall.getTeamRuns(), lastBall.getTeamLegalBalls())
            : 0.0;

        int recentRuns = 0;
        int recentLegal = 0;
        int recentWickets = 0;
        int recentBoundaries = 0;
        List<RecentBallPulse> recentPills = new ArrayList<>(recentWindow.size());

        for (Ball b : recentWindow) {
            recentRuns += b.getRuns();
            if (b.isLegal()) recentLegal++;
            if (b.isWicket()) recentWickets++;
            boolean isBoundary = b.getBatsmanRuns() == 4 || b.getBatsmanRuns() == 6;
            if (isBoundary) recentBoundaries++;

            recentPills.add(new RecentBallPulse(
                b.getSeq(),
                (b.getOverNumber() - 1) + "." + b.getBallNumber(),
                formatBallBadge(b),
                b.getRuns(),
                b.isWicket(),
                isBoundary,
                b.getExtraType().name()
            ));
        }

        double recentRunRate = calculateRunRate(recentRuns, recentLegal);
        double rawScore = total == 0
            ? 50.0
            : 50.0 + (recentRunRate - 8.0) * 4.5 + (recentBoundaries * 4.0) - (recentWickets * 14.0);
        int momentumScore = (int) Math.max(5, Math.min(98, Math.round(rawScore)));

        String momentumLabel = "Balanced";
        if (recentWickets >= 2 && momentumScore < 42) {
            momentumLabel = "Wicket Storm";
        } else if (momentumScore >= 72) {
            momentumLabel = "Surging";
        } else if (momentumScore >= 58) {
            momentumLabel = "Batting Edge";
        } else if (momentumScore <= 38) {
            momentumLabel = "Bowling Pressure";
        }

        List<OverSummary> allOvers = deriveScorecard(inningsBalls).overs();
        int overStart = Math.max(0, allOvers.size() - 8);
        List<OverSummary> timeline = allOvers.subList(overStart, allOvers.size());

        return new MatchPulseData(
            momentumScore,
            momentumLabel,
            recentRunRate,
            overallRunRate,
            recentRuns,
            recentWickets,
            recentBoundaries,
            recentPills,
            List.copyOf(timeline)
        );
    }

    private double round1(double val) {
        return BigDecimal.valueOf(val).setScale(1, RoundingMode.HALF_UP).doubleValue();
    }

    private double round2(double val) {
        return BigDecimal.valueOf(val).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    private static class MutableBatter {
        final String name;
        int runs, balls, fours, sixes;
        boolean isOut;
        String dismissal;
        MutableBatter(String name) { this.name = name; }
    }

    private static class MutableBowler {
        final String name;
        int legalBalls, runsConceded, wickets, wides, noBalls;
        MutableBowler(String name) { this.name = name; }
    }

    private static class MutableOver {
        final int innings, over;
        int runs, wickets, legalBalls;
        final List<String> balls = new ArrayList<>();
        MutableOver(int innings, int over) { this.innings = innings; this.over = over; }
    }
}

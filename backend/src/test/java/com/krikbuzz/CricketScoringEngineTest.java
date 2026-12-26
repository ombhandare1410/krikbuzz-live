package com.krikbuzz;

import com.krikbuzz.model.Ball;
import com.krikbuzz.model.ExtraType;
import com.krikbuzz.scoring.CricketScoringEngine;
import com.krikbuzz.scoring.CricketScoringEngine.AppliedDelivery;
import com.krikbuzz.scoring.CricketScoringEngine.DeliveryInput;
import com.krikbuzz.scoring.CricketScoringEngine.DerivedScorecard;
import com.krikbuzz.scoring.CricketScoringEngine.InningsState;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CricketScoringEngineTest {

    private final CricketScoringEngine engine = new CricketScoringEngine();
    private final InningsState fresh = new InningsState(0, 0, 0, 0, 10, null);

    @Test
    void scoresDotSingleDoubleFourSixAndWicketAccurately() {
        AppliedDelivery dot = engine.applyDelivery(fresh, new DeliveryInput(0, 0, ExtraType.NONE, false, null));
        assertThat(dot.teamRuns()).isZero();
        assertThat(dot.teamLegalBalls()).isEqualTo(1);
        assertThat(dot.oversDisplay()).isEqualTo("0.1");

        AppliedDelivery single = engine.applyDelivery(fresh, new DeliveryInput(1, 0, ExtraType.NONE, false, null));
        assertThat(single.teamRuns()).isEqualTo(1);
        assertThat(single.shouldRotateStrike()).isTrue();

        AppliedDelivery four = engine.applyDelivery(fresh, new DeliveryInput(4, 0, ExtraType.NONE, false, null));
        assertThat(four.teamRuns()).isEqualTo(4);

        AppliedDelivery six = engine.applyDelivery(fresh, new DeliveryInput(6, 0, ExtraType.NONE, false, null));
        assertThat(six.teamRuns()).isEqualTo(6);

        AppliedDelivery wicket = engine.applyDelivery(fresh, new DeliveryInput(0, 0, ExtraType.NONE, true, "Bowled"));
        assertThat(wicket.wicket()).isTrue();
        assertThat(wicket.teamWickets()).isEqualTo(1);
        assertThat(wicket.teamLegalBalls()).isEqualTo(1);
    }

    @Test
    void wideAndNoBallAreNotLegalBallsWhileByesAndLegByesAreLegal() {
        assertThat(engine.isLegalDelivery(ExtraType.WIDE)).isFalse();
        assertThat(engine.isLegalDelivery(ExtraType.NO_BALL)).isFalse();
        assertThat(engine.isLegalDelivery(ExtraType.BYE)).isTrue();
        assertThat(engine.isLegalDelivery(ExtraType.LEG_BYE)).isTrue();

        InningsState atFive = new InningsState(10, 0, 5, 0, 10, null);

        AppliedDelivery wide = engine.applyDelivery(atFive, new DeliveryInput(0, 1, ExtraType.WIDE, false, null));
        assertThat(wide.legal()).isFalse();
        assertThat(wide.teamRuns()).isEqualTo(11);
        assertThat(wide.teamLegalBalls()).isEqualTo(5);
        assertThat(wide.overCompleted()).isFalse();

        AppliedDelivery noBallFour = engine.applyDelivery(atFive, new DeliveryInput(4, 1, ExtraType.NO_BALL, false, null));
        assertThat(noBallFour.legal()).isFalse();
        assertThat(noBallFour.teamRuns()).isEqualTo(15);
        assertThat(noBallFour.teamLegalBalls()).isEqualTo(5);

        AppliedDelivery legByeCompleteOver = engine.applyDelivery(atFive, new DeliveryInput(0, 2, ExtraType.LEG_BYE, false, null));
        assertThat(legByeCompleteOver.legal()).isTrue();
        assertThat(legByeCompleteOver.teamRuns()).isEqualTo(12);
        assertThat(legByeCompleteOver.teamLegalBalls()).isEqualTo(6);
        assertThat(legByeCompleteOver.oversDisplay()).isEqualTo("1.0");
        assertThat(legByeCompleteOver.overCompleted()).isTrue();
    }

    @Test
    void calculatesRunRateRequiredRunRateAndDerivesScorecard() {
        assertThat(engine.calculateRunRate(45, 27)).isEqualTo(10.0);
        assertThat(engine.calculateRunRate(0, 0)).isEqualTo(0.0);
        assertThat(engine.calculateRequiredRunRate(36, 18)).isEqualTo(12.0);
        assertThat(engine.isInningsComplete(10, 12, 10, 40, null)).isTrue();
        assertThat(engine.isInningsComplete(2, 60, 10, 90, null)).isTrue();
        assertThat(engine.isInningsComplete(2, 24, 10, 91, 91)).isTrue();

        Ball b1 = makeBall(1, 1, 1, true, 4, 4, 0, ExtraType.NONE, false, 4, 0, 1);
        Ball b2 = makeBall(2, 1, 2, false, 1, 0, 1, ExtraType.WIDE, false, 5, 0, 1);
        Ball b3 = makeBall(3, 1, 2, true, 1, 0, 1, ExtraType.BYE, false, 6, 0, 2);

        DerivedScorecard sc = engine.deriveScorecard(List.of(b1, b2, b3));
        assertThat(sc.batters().get(0).runs()).isEqualTo(4);
        assertThat(sc.batters().get(0).balls()).isEqualTo(2); // Wide excluded from balls faced
        assertThat(sc.bowlers().get(0).legalBalls()).isEqualTo(2); // 3 seq events, 2 legal balls
        assertThat(sc.bowlers().get(0).runsConceded()).isEqualTo(5); // Bye not charged to bowler
        assertThat(sc.extras().get("total")).isEqualTo(2);
    }

    private Ball makeBall(int seq, int over, int ballNum, boolean legal, int runs, int batRuns,
                          int extRuns, ExtraType extType, boolean wkt, int tRuns, int tWkts, int tLegal) {
        Ball b = new Ball();
        b.setSeq(seq);
        b.setInningsNumber(1);
        b.setOverNumber(over);
        b.setBallNumber(ballNum);
        b.setLegal(legal);
        b.setRuns(runs);
        b.setBatsmanRuns(batRuns);
        b.setExtraRuns(extRuns);
        b.setExtraType(extType);
        b.setWicket(wkt);
        b.setBatterName("Virat Kohli");
        b.setNonStrikerName("Rohit Sharma");
        b.setBowlerName("Pat Cummins");
        b.setTeamRuns(tRuns);
        b.setTeamWickets(tWkts);
        b.setTeamLegalBalls(tLegal);
        return b;
    }
}

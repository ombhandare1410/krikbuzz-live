package com.krikbuzz;

import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine.DeliveryInput;
import com.krikbuzz.simulator.BallSimulatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles("test")
class BallSimulatorTest {

    @Autowired private BallSimulatorService simulatorService;
    @Autowired private MatchRepository matchRepository;
    @Autowired private InningsRepository inningsRepository;
    @Autowired private BallRepository ballRepository;
    @Autowired private TeamRepository teamRepository;

    @Test
    void generatesIncreasingSeqPersistsBallsAndTransitionsInningsWithoutErasingHistory() {
        String matchId = "sim_test_" + System.nanoTime();
        Team teamA = teamRepository.findByCode("IND").orElseThrow();
        Team teamB = teamRepository.findByCode("AUS").orElseThrow();

        CricketMatch match = new CricketMatch();
        match.setId(matchId);
        match.setTitle("Sim Test T2");
        match.setVenue("Test Stadium");
        match.setFormat("T2");
        match.setMaxOvers(2);
        match.setStatus(MatchStatus.LIVE);
        match.setTeamAId(teamA.getId());
        match.setTeamBId(teamB.getId());
        matchRepository.save(match);

        Innings inn1 = new Innings();
        inn1.setMatchId(matchId);
        inn1.setCycleNumber(1);
        inn1.setInningsNumber(1);
        inn1.setBattingTeamId(teamA.getId());
        inn1.setBowlingTeamId(teamB.getId());
        inningsRepository.save(inn1);

        // Drive 13 legal deliveries (12 finishes Innings 1 of T2, 13th starts Innings 2)
        boolean enteredInnings2 = false;
        for (int i = 0; i < 13; i++) {
            var res = simulatorService.simulateSingleBall(
                matchId,
                new DeliveryInput(1, 0, ExtraType.NONE, false, null)
            );
            if (res.ball().innings() == 2) {
                enteredInnings2 = true;
            }
        }

        assertThat(enteredInnings2).isTrue();

        List<Ball> allBalls = ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc(matchId, 0);
        assertThat(allBalls).hasSize(13);
        for (int i = 1; i < allBalls.size(); i++) {
            assertThat(allBalls.get(i).getSeq()).isEqualTo(allBalls.get(i - 1).getSeq() + 1);
        }

        // Innings 2 has target = 13 (12 runs + 1) and Innings 1 balls remain intact
        Innings inn2 = inningsRepository
            .findByMatchIdAndCycleNumberAndInningsNumber(matchId, 1, 2)
            .orElseThrow();
        assertThat(inn2.getTarget()).isEqualTo(13);
        assertThat(ballRepository.countByMatchIdAndCycleNumberAndInningsNumber(matchId, 1, 1)).isEqualTo(12);
    }
}

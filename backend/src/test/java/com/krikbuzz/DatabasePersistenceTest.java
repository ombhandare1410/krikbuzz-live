package com.krikbuzz;

import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
class DatabasePersistenceTest {

    @Autowired private UserRepository userRepository;
    @Autowired private MatchRepository matchRepository;
    @Autowired private BallRepository ballRepository;

    @Test
    void persistsUsersMatchesAndEnforcesUniqueMatchSeqConstraint() {
        // Seeded demo match exists
        assertThat(matchRepository.findById("demo")).isPresent();

        // Persist user
        User u = new User();
        u.setEmail("persist_" + System.nanoTime() + "@krikbuzz.live");
        u.setName("Persist Fan");
        u.setPasswordHash("bcrypt_hash");
        u.setRole(Role.FAN);
        User savedUser = userRepository.save(u);
        assertThat(userRepository.findById(savedUser.getId())).isPresent();

        // Persist ball and assert duplicate (match_id, seq) throws DataIntegrityViolationException
        int uniqueSeq = 500_000 + (int) (System.nanoTime() % 100_000);
        Ball b1 = buildSampleBall("demo", uniqueSeq);
        ballRepository.saveAndFlush(b1);

        Ball duplicate = buildSampleBall("demo", uniqueSeq);
        assertThatThrownBy(() -> ballRepository.saveAndFlush(duplicate))
            .isInstanceOf(DataIntegrityViolationException.class);
    }

    private Ball buildSampleBall(String matchId, int seq) {
        Ball b = new Ball();
        b.setMatchId(matchId);
        b.setCycleNumber(1);
        b.setSeq(seq);
        b.setInningsNumber(1);
        b.setOverNumber(1);
        b.setBallNumber(1);
        b.setLegal(true);
        b.setRuns(4);
        b.setBatsmanRuns(4);
        b.setExtraRuns(0);
        b.setExtraType(ExtraType.NONE);
        b.setWicket(false);
        b.setBatterName("Rohit Sharma");
        b.setNonStrikerName("Yashasvi Jaiswal");
        b.setBowlerName("Pat Cummins");
        b.setBattingTeam("India");
        b.setBowlingTeam("Australia");
        b.setTeamRuns(4);
        b.setTeamWickets(0);
        b.setTeamLegalBalls(1);
        return b;
    }
}

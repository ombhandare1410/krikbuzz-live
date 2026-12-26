package com.krikbuzz.repository;

import com.krikbuzz.model.Ball;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface BallRepository extends JpaRepository<Ball, String> {
    List<Ball> findByMatchIdAndSeqGreaterThanOrderBySeqAsc(String matchId, int seq);
    List<Ball> findByMatchIdAndCycleNumberAndInningsNumberOrderBySeqAsc(String matchId, int cycleNumber, int inningsNumber);
    List<Ball> findByMatchIdAndCycleNumberAndInningsNumberAndOverNumberOrderBySeqAsc(
        String matchId, int cycleNumber, int inningsNumber, int overNumber
    );
    boolean existsByMatchIdAndCycleNumberAndInningsNumberAndOverNumber(
        String matchId, int cycleNumber, int inningsNumber, int overNumber
    );
    Optional<Ball> findTopByMatchIdAndCycleNumberAndInningsNumberOrderBySeqDesc(String matchId, int cycleNumber, int inningsNumber);
    Optional<Ball> findTopByMatchIdOrderBySeqDesc(String matchId);
    List<Ball> findTop15ByMatchIdOrderBySeqDesc(String matchId);
    long countByMatchIdAndCycleNumberAndInningsNumber(String matchId, int cycleNumber, int inningsNumber);
    void deleteByMatchId(String matchId);
}

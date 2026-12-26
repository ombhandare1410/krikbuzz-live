package com.krikbuzz.repository;

import com.krikbuzz.model.Prediction;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface PredictionRepository extends JpaRepository<Prediction, String> {
    List<Prediction> findTop40ByMatchIdAndUserIdOrderByCreatedAtDesc(String matchId, String userId);
    boolean existsByUserIdAndMatchIdAndCycleNumberAndInningsNumberAndOverNumber(
        String userId, String matchId, int cycleNumber, int inningsNumber, int overNumber
    );
    List<Prediction> findByMatchIdAndCycleNumberAndInningsNumberAndOverNumberAndScoredFalse(
        String matchId, int cycleNumber, int inningsNumber, int overNumber
    );
    void deleteByMatchId(String matchId);
}

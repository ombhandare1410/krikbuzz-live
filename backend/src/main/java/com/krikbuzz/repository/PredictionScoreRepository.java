package com.krikbuzz.repository;

import com.krikbuzz.model.PredictionScore;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PredictionScoreRepository extends JpaRepository<PredictionScore, String> {
    List<PredictionScore> findByMatchIdOrderByCreatedAtAsc(String matchId);
    Optional<PredictionScore> findByPredictionId(String predictionId);
    void deleteByMatchId(String matchId);
}

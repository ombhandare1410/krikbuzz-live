package com.krikbuzz.repository;

import com.krikbuzz.model.Innings;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InningsRepository extends JpaRepository<Innings, String> {
    Optional<Innings> findByMatchIdAndCycleNumberAndInningsNumber(String matchId, int cycleNumber, int inningsNumber);
    List<Innings> findByMatchIdAndCycleNumberOrderByInningsNumberAsc(String matchId, int cycleNumber);
    void deleteByMatchId(String matchId);
}

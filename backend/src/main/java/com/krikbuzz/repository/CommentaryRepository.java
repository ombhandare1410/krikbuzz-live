package com.krikbuzz.repository;

import com.krikbuzz.model.Commentary;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface CommentaryRepository extends JpaRepository<Commentary, String> {
    Optional<Commentary> findByBallId(String ballId);
    Optional<Commentary> findByMatchIdAndSeq(String matchId, int seq);
    void deleteByMatchId(String matchId);
}

package com.krikbuzz.repository;

import com.krikbuzz.model.CricketMatch;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface MatchRepository extends JpaRepository<CricketMatch, String> {
    List<CricketMatch> findAllByOrderByCreatedAtAsc();
}

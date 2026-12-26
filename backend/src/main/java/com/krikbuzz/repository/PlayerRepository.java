package com.krikbuzz.repository;

import com.krikbuzz.model.Player;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface PlayerRepository extends JpaRepository<Player, String> {
    List<Player> findByTeamIdOrderByOrderIdxAsc(String teamId);
    Optional<Player> findByTeamIdAndOrderIdx(String teamId, int orderIdx);
}

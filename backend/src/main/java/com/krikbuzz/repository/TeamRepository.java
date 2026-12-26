package com.krikbuzz.repository;

import com.krikbuzz.model.Team;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface TeamRepository extends JpaRepository<Team, String> {
    Optional<Team> findByCode(String code);
}

package com.krikbuzz.repository;

import com.krikbuzz.model.ChatMessage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, String> {
    List<ChatMessage> findTop60ByMatchIdOrderByCreatedAtDesc(String matchId);
    void deleteByMatchId(String matchId);
}

package com.krikbuzz.service;

import com.krikbuzz.exception.ApiException;
import com.krikbuzz.model.ChatMessage;
import com.krikbuzz.repository.ChatMessageRepository;
import com.krikbuzz.repository.MatchRepository;
import com.krikbuzz.security.AuthenticatedUser;
import com.krikbuzz.service.ChatRateLimiter.RateLimitResult;
import com.krikbuzz.service.GeminiService.ModerationResult;
import com.krikbuzz.websocket.MatchWebSocketHandler;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ChatService {

    private final MatchRepository matchRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatRateLimiter chatRateLimiter;
    private final GeminiService geminiService;
    private final MatchWebSocketHandler wsHandler;

    public ChatService(
        MatchRepository matchRepository,
        ChatMessageRepository chatMessageRepository,
        ChatRateLimiter chatRateLimiter,
        GeminiService geminiService,
        MatchWebSocketHandler wsHandler
    ) {
        this.matchRepository = matchRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.chatRateLimiter = chatRateLimiter;
        this.geminiService = geminiService;
        this.wsHandler = wsHandler;
    }

    public List<Map<String, Object>> getRecentMessages(String matchId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found.");
        }
        List<ChatMessage> recent = new ArrayList<>(chatMessageRepository.findTop60ByMatchIdOrderByCreatedAtDesc(matchId));
        Collections.reverse(recent);
        return recent.stream().map(this::toMessageMap).toList();
    }

    public RateLimitResult checkRateLimit(String userId) {
        return chatRateLimiter.checkAndConsume(userId);
    }

    @Transactional
    public Map<String, Object> postSafeMessage(String matchId, AuthenticatedUser user, String rawText) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match '" + matchId + "' not found.");
        }

        String text = rawText.trim();
        ModerationResult moderation = geminiService.moderateChatMessage(text);
        if (!moderation.allowed()) {
            throw new ApiException(
                HttpStatus.UNPROCESSABLE_ENTITY,
                moderation.reason() != null ? moderation.reason() : "Message blocked by AI moderation."
            );
        }

        ChatMessage msg = new ChatMessage();
        msg.setMatchId(matchId);
        msg.setUserId(user.userId());
        msg.setUserName(user.name());
        msg.setText(text);

        ChatMessage saved = chatMessageRepository.save(msg);
        Map<String, Object> dto = toMessageMap(saved);

        wsHandler.broadcastEvent(matchId, Map.of(
            "type", "chat",
            "matchId", matchId,
            "message", dto
        ));

        return dto;
    }

    private Map<String, Object> toMessageMap(ChatMessage m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("matchId", m.getMatchId());
        map.put("userId", m.getUserId());
        map.put("userName", m.getUserName());
        map.put("text", m.getText());
        map.put("createdAt", m.getCreatedAt() != null ? m.getCreatedAt().toString() : null);
        return map;
    }
}

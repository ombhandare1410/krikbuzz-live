package com.krikbuzz;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.service.ChatRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class FanChatModerationAndRateLimitTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private ChatRateLimiter chatRateLimiter;

    @BeforeEach
    void clearRateLimiter() {
        chatRateLimiter.reset();
    }

    @Test
    void enforcesAuthAiModeration422PersistenceAndRateLimit429() throws Exception {
        mockMvc.perform(post("/api/matches/demo/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"Hello!\"}"))
            .andExpect(status().isUnauthorized());

        String email = "chat_fan_" + System.nanoTime() + "@krikbuzz.live";
        MvcResult signup = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"Password123!","name":"Chat Fan"}
                    """.formatted(email)))
            .andExpect(status().isCreated())
            .andReturn();
        String token = objectMapper.readTree(signup.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/matches/demo/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"You are a fucking idiot!\"}"))
            .andExpect(status().isUnprocessableEntity())
            .andExpect(jsonPath("$.error").isNotEmpty());

        chatRateLimiter.reset();

        for (int i = 1; i <= 5; i++) {
            mockMvc.perform(post("/api/matches/demo/chat")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"text\":\"What a classic cover drive #" + i + "!\"}"))
                .andExpect(status().isCreated())
                .andExpect(header().string("X-RateLimit-Limit", "5"))
                .andExpect(jsonPath("$.message.userName").value("Chat Fan"));
        }

        mockMvc.perform(post("/api/matches/demo/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"Message #6 should hit rate limit\"}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(header().exists("Retry-After"));

        mockMvc.perform(get("/api/matches/demo/chat"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.messages").isArray());
    }
}

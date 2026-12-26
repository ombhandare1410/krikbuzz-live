package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void signupLoginJwtAndRoleEnforcementWorkCorrectly() throws Exception {
        String email = "fan_" + System.nanoTime() + "@test.krikbuzz.live";

        // 1. Signup ignores client-supplied ADMIN role and assigns FAN
        String signupPayload = """
            {"email":"%s","password":"Password123!","name":"Test Fan","role":"ADMIN"}
            """.formatted(email);

        MvcResult signupRes = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupPayload))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.email").value(email))
            .andExpect(jsonPath("$.user.role").value("FAN"))
            .andReturn();

        JsonNode signupJson = objectMapper.readTree(signupRes.getResponse().getContentAsString());
        String fanToken = signupJson.get("token").asText();
        assertThat(fanToken).isNotBlank();

        // 2. Duplicate email rejected with 409
        mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content(signupPayload))
            .andExpect(status().isConflict());

        // 3. Invalid password rejected with 401
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"WrongPassword"}
                    """.formatted(email)))
            .andExpect(status().isUnauthorized());

        // 4. Valid login returns token and FAN role
        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"Password123!"}
                    """.formatted(email)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.token").isNotEmpty())
            .andExpect(jsonPath("$.user.role").value("FAN"));

        // 5. Protected /api/auth/me validates JWT
        mockMvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer invalid.jwt.token"))
            .andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + fanToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.email").value(email));

        // 6. FAN cannot access ADMIN simulate endpoint (403)
        mockMvc.perform(post("/api/matches/demo/simulate")
                .header("Authorization", "Bearer " + fanToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"ball\"}"))
            .andExpect(status().isForbidden());

        // 7. Seeded ADMIN can login and invoke simulate endpoint (200)
        MvcResult adminLogin = mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"admin@krikbuzz.live","password":"AdminTestPassword123!"}
                    """))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.user.role").value("ADMIN"))
            .andReturn();

        String adminToken = objectMapper.readTree(adminLogin.getResponse().getContentAsString())
            .get("token").asText();

        mockMvc.perform(post("/api/matches/demo/simulate")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"action\":\"ball\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.ball.type").value("ball"))
            .andExpect(jsonPath("$.ball.seq").isNumber());
    }
}

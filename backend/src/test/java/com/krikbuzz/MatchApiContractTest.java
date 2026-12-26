package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.simulator.BallSimulatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class MatchApiContractTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private BallSimulatorService simulatorService;
    @Autowired private ObjectMapper objectMapper;

    @Test
    void verifiesAllPhase1RestContracts() throws Exception {
        simulatorService.simulateSingleBall("demo");

        // GET /api/health
        mockMvc.perform(get("/api/health"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("ok"));

        // GET /api/matches
        mockMvc.perform(get("/api/matches"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.matches[0].id").value("demo"));

        // GET /api/matches/demo, /state, /scorecard
        mockMvc.perform(get("/api/matches/demo"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scoreboard.overs").isString());

        mockMvc.perform(get("/api/matches/demo/state"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.matchId").value("demo"));

        mockMvc.perform(get("/api/matches/demo/scorecard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.innings").isArray());

        // GET /api/matches/demo/balls?since=0
        MvcResult ballsRes = mockMvc.perform(get("/api/matches/demo/balls?since=0"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balls").isArray())
            .andReturn();

        JsonNode ballsArray = objectMapper.readTree(ballsRes.getResponse().getContentAsString()).get("balls");
        assertThat(ballsArray.size()).isGreaterThan(0);
        int lastSeq = ballsArray.get(ballsArray.size() - 1).get("seq").asInt();

        // GET /api/matches/demo/balls?since=<lastSeq> returns empty array
        mockMvc.perform(get("/api/matches/demo/balls?since=" + lastSeq))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.balls").isEmpty());

        // Unknown match -> 404
        mockMvc.perform(get("/api/matches/unknown-match/balls?since=0"))
            .andExpect(status().isNotFound());
    }
}

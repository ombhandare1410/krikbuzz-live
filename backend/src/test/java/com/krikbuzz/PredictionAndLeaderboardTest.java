package com.krikbuzz;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine.DeliveryInput;
import com.krikbuzz.service.PredictionService;
import com.krikbuzz.simulator.BallSimulatorService;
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
class PredictionAndLeaderboardTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private PredictionService predictionService;
    @Autowired private BallSimulatorService simulatorService;
    @Autowired private MatchRepository matchRepository;
    @Autowired private InningsRepository inningsRepository;
    @Autowired private TeamRepository teamRepository;

    @Test
    void bucketScoringRulesAward10Exact3AdjacentAnd0Opposite() {
        assertThat(predictionService.getBucketForRuns(0)).isEqualTo("0-5");
        assertThat(predictionService.getBucketForRuns(5)).isEqualTo("0-5");
        assertThat(predictionService.getBucketForRuns(6)).isEqualTo("6-10");
        assertThat(predictionService.getBucketForRuns(10)).isEqualTo("6-10");
        assertThat(predictionService.getBucketForRuns(11)).isEqualTo("11+");

        var exact = predictionService.scorePredictionBucket("6-10", 8);
        assertThat(exact.points()).isEqualTo(10);
        assertThat(exact.exact()).isTrue();

        var adjLow = predictionService.scorePredictionBucket("0-5", 8);
        assertThat(adjLow.points()).isEqualTo(3);
        assertThat(adjLow.exact()).isFalse();

        var adjHigh = predictionService.scorePredictionBucket("11+", 8);
        assertThat(adjHigh.points()).isEqualTo(3);

        var opposite = predictionService.scorePredictionBucket("0-5", 14);
        assertThat(opposite.points()).isEqualTo(0);
    }

    @Test
    void enforcesOverLockingDuplicateRejectionAutoScoringAndLiveLeaderboard() throws Exception {
        String matchId = "pred_test_" + System.nanoTime();
        Team teamA = teamRepository.findByCode("IND").orElseThrow();
        Team teamB = teamRepository.findByCode("AUS").orElseThrow();

        CricketMatch m = new CricketMatch();
        m.setId(matchId);
        m.setTitle("Prediction Test Match");
        m.setVenue("Test Arena");
        m.setFormat("T5");
        m.setMaxOvers(5);
        m.setStatus(MatchStatus.LIVE);
        m.setTeamAId(teamA.getId());
        m.setTeamBId(teamB.getId());
        matchRepository.save(m);

        Innings inn1 = new Innings();
        inn1.setMatchId(matchId);
        inn1.setCycleNumber(1);
        inn1.setInningsNumber(1);
        inn1.setBattingTeamId(teamA.getId());
        inn1.setBowlingTeamId(teamB.getId());
        inningsRepository.save(inn1);

        String fan1Token = signupAndGetToken("pred_fan1_" + System.nanoTime() + "@krikbuzz.live", "Exact Fan");
        String fan2Token = signupAndGetToken("pred_fan2_" + System.nanoTime() + "@krikbuzz.live", "Adjacent Fan");

        mockMvc.perform(post("/api/matches/" + matchId + "/predictions")
                .header("Authorization", "Bearer " + fan1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"innings\":1,\"over\":1,\"bucket\":\"6-10\"}"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.prediction.bucket").value("6-10"));

        mockMvc.perform(post("/api/matches/" + matchId + "/predictions")
                .header("Authorization", "Bearer " + fan1Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"innings\":1,\"over\":1,\"bucket\":\"11+\"}"))
            .andExpect(status().isConflict());

        mockMvc.perform(post("/api/matches/" + matchId + "/predictions")
                .header("Authorization", "Bearer " + fan2Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"innings\":1,\"over\":1,\"bucket\":\"0-5\"}"))
            .andExpect(status().isCreated());

        simulatorService.simulateSingleBall(matchId, new DeliveryInput(1, 0, ExtraType.NONE, false, null));

        String fan3Token = signupAndGetToken("pred_fan3_" + System.nanoTime() + "@krikbuzz.live", "Late Fan");
        mockMvc.perform(post("/api/matches/" + matchId + "/predictions")
                .header("Authorization", "Bearer " + fan3Token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"innings\":1,\"over\":1,\"bucket\":\"6-10\"}"))
            .andExpect(status().isBadRequest());

        simulatorService.simulateSingleBall(matchId, new DeliveryInput(1, 0, ExtraType.NONE, false, null));
        simulatorService.simulateSingleBall(matchId, new DeliveryInput(1, 0, ExtraType.NONE, false, null));
        simulatorService.simulateSingleBall(matchId, new DeliveryInput(1, 0, ExtraType.NONE, false, null));
        simulatorService.simulateSingleBall(matchId, new DeliveryInput(4, 0, ExtraType.NONE, false, null));
        var sixthBall = simulatorService.simulateSingleBall(matchId, new DeliveryInput(0, 0, ExtraType.NONE, false, null));
        assertThat(sixthBall.overCompleted()).isTrue();

        mockMvc.perform(get("/api/matches/" + matchId + "/leaderboard"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.leaderboard[0].name").value("Exact Fan"))
            .andExpect(jsonPath("$.leaderboard[0].totalPoints").value(10))
            .andExpect(jsonPath("$.leaderboard[0].correctPredictions").value(1))
            .andExpect(jsonPath("$.leaderboard[1].name").value("Adjacent Fan"))
            .andExpect(jsonPath("$.leaderboard[1].totalPoints").value(3));

        mockMvc.perform(get("/api/matches/" + matchId + "/predictions/me")
                .header("Authorization", "Bearer " + fan1Token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.predictions[0].scored").value(true))
            .andExpect(jsonPath("$.predictions[0].actualRuns").value(8))
            .andExpect(jsonPath("$.predictions[0].points").value(10));
    }

    private String signupAndGetToken(String email, String name) throws Exception {
        MvcResult res = mockMvc.perform(post("/api/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"%s","password":"Password123!","name":"%s"}
                    """.formatted(email, name)))
            .andExpect(status().isCreated())
            .andReturn();
        JsonNode json = objectMapper.readTree(res.getResponse().getContentAsString());
        return json.get("token").asText();
    }
}

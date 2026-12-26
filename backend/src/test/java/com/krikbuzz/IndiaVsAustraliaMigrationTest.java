package com.krikbuzz;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.config.DataSeeder;
import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import com.krikbuzz.scoring.CricketScoringEngine.DeliveryInput;
import com.krikbuzz.simulator.BallSimulatorService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IndiaVsAustraliaMigrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private DataSeeder dataSeeder;
    @Autowired private TeamRepository teamRepository;
    @Autowired private PlayerRepository playerRepository;
    @Autowired private MatchRepository matchRepository;
    @Autowired private InningsRepository inningsRepository;
    @Autowired private BallRepository ballRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private BallSimulatorService simulatorService;

    @Test
    void demoMatchIsConfiguredAsIndiaVsAustraliaWithFullSquadsAndGroundedAsk() throws Exception {
        Team india = teamRepository.findByCode("IND").orElseThrow();
        Team australia = teamRepository.findByCode("AUS").orElseThrow();
        assertThat(india.getName()).isEqualTo("India");
        assertThat(australia.getName()).isEqualTo("Australia");

        List<Player> indSquad = playerRepository.findByTeamIdOrderByOrderIdxAsc(india.getId());
        List<Player> ausSquad = playerRepository.findByTeamIdOrderByOrderIdxAsc(australia.getId());
        assertThat(indSquad).hasSize(11);
        assertThat(ausSquad).hasSize(11);
        assertThat(indSquad).extracting(Player::getName).contains("Rohit Sharma", "Virat Kohli", "Jasprit Bumrah");
        assertThat(ausSquad).extracting(Player::getName).contains("Travis Head", "Pat Cummins", "Mitchell Starc");

        mockMvc.perform(get("/api/matches/demo"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id").value("demo"))
            .andExpect(jsonPath("$.title").value("India vs Australia"))
            .andExpect(jsonPath("$.teamA.code").value("IND"))
            .andExpect(jsonPath("$.teamB.code").value("AUS"));

        // Simulate a delivery and verify real IND/AUS players & grounded Ask the Match
        var sim = simulatorService.simulateSingleBall("demo", new DeliveryInput(4, 0, ExtraType.NONE, false, null));
        assertThat(sim.ball().battingTeam()).isIn("India", "Australia");
        assertThat(sim.ball().bowlingTeam()).isIn("India", "Australia");

        MvcResult askIndia = mockMvc.perform(post("/api/matches/demo/ask")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"question\":\"How many runs has India scored?\"}"))
            .andExpect(status().isOk())
            .andReturn();
        String answer = objectMapper.readTree(askIndia.getResponse().getContentAsString()).get("answer").asText();
        assertThat(answer).containsIgnoringCase("India");
        assertThat(answer).doesNotContainIgnoringCase("cannot determine");
    }

    @Test
    void legacyDemoMatchReconcilesCleanlyToIndVsAusWhilePreservingUsers() {
        // Persist an unrelated fan user who must survive migration
        String userEmail = "survivor_" + System.nanoTime() + "@krikbuzz.live";
        User fan = new User();
        fan.setEmail(userEmail);
        fan.setName("Preserved Fan");
        fan.setPasswordHash("hashed");
        fan.setRole(Role.FAN);
        userRepository.saveAndFlush(fan);

        // Create legacy fictional teams and temporarily point `demo` at them
        Team legacyA = teamRepository.findByCode("MUM").orElseGet(() -> {
            Team t = new Team();
            t.setCode("MUM");
            t.setName("Mumbai Mavericks");
            return teamRepository.saveAndFlush(t);
        });
        Team legacyB = teamRepository.findByCode("BLR").orElseGet(() -> {
            Team t = new Team();
            t.setCode("BLR");
            t.setName("Bengaluru Blazers");
            return teamRepository.saveAndFlush(t);
        });

        CricketMatch demo = matchRepository.findById("demo").orElseThrow();
        demo.setTitle("Mumbai Mavericks vs Bengaluru Blazers");
        demo.setTeamAId(legacyA.getId());
        demo.setTeamBId(legacyB.getId());
        matchRepository.saveAndFlush(demo);

        // Run controlled seeder reconciliation
        dataSeeder.ensureSeedData();

        CricketMatch migrated = matchRepository.findById("demo").orElseThrow();
        Team india = teamRepository.findByCode("IND").orElseThrow();
        Team australia = teamRepository.findByCode("AUS").orElseThrow();

        assertThat(migrated.getTitle()).isEqualTo("India vs Australia");
        assertThat(migrated.getTeamAId()).isEqualTo(india.getId());
        assertThat(migrated.getTeamBId()).isEqualTo(australia.getId());
        assertThat(migrated.getLastSeq()).isZero();
        assertThat(ballRepository.findByMatchIdAndSeqGreaterThanOrderBySeqAsc("demo", 0)).isEmpty();
        assertThat(inningsRepository.findByMatchIdAndCycleNumberAndInningsNumber("demo", 1, 1)).isPresent();

        // Confirm unrelated user was preserved
        assertThat(userRepository.findByEmailIgnoreCase(userEmail)).isPresent();
    }
}

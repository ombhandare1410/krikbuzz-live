package com.krikbuzz.config;

import com.krikbuzz.model.*;
import com.krikbuzz.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

@Component
public class DataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataSeeder.class);

    private record SeedPlayer(String name, String role, int orderIdx) {}

    private static final List<SeedPlayer> INDIA_PLAYERS = List.of(
        new SeedPlayer("Rohit Sharma", "BATTER", 1),
        new SeedPlayer("Yashasvi Jaiswal", "BATTER", 2),
        new SeedPlayer("Virat Kohli", "BATTER", 3),
        new SeedPlayer("Suryakumar Yadav", "BATTER", 4),
        new SeedPlayer("Rishabh Pant", "WICKET_KEEPER", 5),
        new SeedPlayer("Hardik Pandya", "ALL_ROUNDER", 6),
        new SeedPlayer("Ravindra Jadeja", "ALL_ROUNDER", 7),
        new SeedPlayer("Axar Patel", "ALL_ROUNDER", 8),
        new SeedPlayer("Kuldeep Yadav", "BOWLER", 9),
        new SeedPlayer("Jasprit Bumrah", "BOWLER", 10),
        new SeedPlayer("Arshdeep Singh", "BOWLER", 11)
    );

    private static final List<SeedPlayer> AUSTRALIA_PLAYERS = List.of(
        new SeedPlayer("Travis Head", "BATTER", 1),
        new SeedPlayer("Mitchell Marsh", "ALL_ROUNDER", 2),
        new SeedPlayer("Steven Smith", "BATTER", 3),
        new SeedPlayer("Glenn Maxwell", "ALL_ROUNDER", 4),
        new SeedPlayer("Josh Inglis", "WICKET_KEEPER", 5),
        new SeedPlayer("Tim David", "BATTER", 6),
        new SeedPlayer("Marcus Stoinis", "ALL_ROUNDER", 7),
        new SeedPlayer("Pat Cummins", "BOWLER", 8),
        new SeedPlayer("Mitchell Starc", "BOWLER", 9),
        new SeedPlayer("Adam Zampa", "BOWLER", 10),
        new SeedPlayer("Josh Hazlewood", "BOWLER", 11)
    );

    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final PlayerRepository playerRepository;
    private final MatchRepository matchRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final CommentaryRepository commentaryRepository;
    private final PredictionRepository predictionRepository;
    private final PredictionScoreRepository predictionScoreRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final PasswordEncoder passwordEncoder;

    private final String adminEmail;
    private final String adminPassword;
    private final String adminName;
    private final int demoMaxOvers;

    public DataSeeder(
        UserRepository userRepository,
        TeamRepository teamRepository,
        PlayerRepository playerRepository,
        MatchRepository matchRepository,
        InningsRepository inningsRepository,
        BallRepository ballRepository,
        CommentaryRepository commentaryRepository,
        PredictionRepository predictionRepository,
        PredictionScoreRepository predictionScoreRepository,
        ChatMessageRepository chatMessageRepository,
        PasswordEncoder passwordEncoder,
        @Value("${krikbuzz.admin.email:admin@krikbuzz.live}") String adminEmail,
        @Value("${krikbuzz.admin.password:ChangeMeAdmin123!}") String adminPassword,
        @Value("${krikbuzz.admin.name:Match Referee}") String adminName,
        @Value("${krikbuzz.simulator.demo-max-overs:10}") int demoMaxOvers
    ) {
        this.userRepository = userRepository;
        this.teamRepository = teamRepository;
        this.playerRepository = playerRepository;
        this.matchRepository = matchRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.commentaryRepository = commentaryRepository;
        this.predictionRepository = predictionRepository;
        this.predictionScoreRepository = predictionScoreRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.passwordEncoder = passwordEncoder;
        this.adminEmail = adminEmail.toLowerCase();
        this.adminPassword = adminPassword;
        this.adminName = adminName;
        this.demoMaxOvers = Math.max(2, demoMaxOvers);
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        ensureSeedData();
    }

    @Transactional
    public void ensureSeedData() {
        // 1. Seed Admin Account (preserves all existing users)
        if (!userRepository.existsByEmailIgnoreCase(adminEmail)) {
            User admin = new User();
            admin.setEmail(adminEmail);
            admin.setName(adminName);
            admin.setPasswordHash(passwordEncoder.encode(adminPassword));
            admin.setRole(Role.ADMIN);
            userRepository.save(admin);
        }

        // 2. Seed India (IND) & Australia (AUS) teams + 11-player squads
        Team india = teamRepository.findByCode("IND").orElseGet(() -> {
            Team t = new Team();
            t.setCode("IND");
            t.setName("India");
            t.setColor("#2563eb");
            return teamRepository.save(t);
        });

        Team australia = teamRepository.findByCode("AUS").orElseGet(() -> {
            Team t = new Team();
            t.setCode("AUS");
            t.setName("Australia");
            t.setColor("#eab308");
            return teamRepository.save(t);
        });

        seedSquad(india.getId(), INDIA_PLAYERS);
        seedSquad(australia.getId(), AUSTRALIA_PLAYERS);

        // 3. Seed or reconcile the always-live `demo` match as India vs Australia
        Optional<CricketMatch> existingDemoOpt = matchRepository.findById("demo");
        if (existingDemoOpt.isEmpty()) {
            CricketMatch match = new CricketMatch();
            match.setId("demo");
            match.setTitle("India vs Australia");
            match.setVenue("Melbourne Cricket Ground (MCG)");
            match.setFormat("T" + demoMaxOvers);
            match.setMaxOvers(demoMaxOvers);
            match.setStatus(MatchStatus.LIVE);
            match.setTeamAId(india.getId());
            match.setTeamBId(australia.getId());
            match.setCurrentCycle(1);
            match.setCurrentInnings(1);
            match.setLastSeq(0);
            matchRepository.save(match);

            createInitialInnings("demo", india.getId(), australia.getId());
        } else {
            CricketMatch demo = existingDemoOpt.get();
            boolean isAlreadyIndVsAus =
                india.getId().equals(demo.getTeamAId()) && australia.getId().equals(demo.getTeamBId());

            if (!isAlreadyIndVsAus) {
                log.info("Reconciling legacy demo match '{}' -> India vs Australia while preserving users.", demo.getTitle());
                reconcileLegacyDemoMatch(demo, india, australia);
            } else if (inningsRepository.findByMatchIdAndCycleNumberAndInningsNumber(
                "demo", demo.getCurrentCycle(), demo.getCurrentInnings()).isEmpty()) {
                createInitialInnings("demo", india.getId(), australia.getId());
            }
        }
    }

    /**
     * Controlled reconciliation safeguard (mirrors Flyway V2 for environments where Flyway is disabled,
     * such as H2 tests): clears only legacy `demo` dependent rows in FK-safe order and preserves all users.
     */
    private void reconcileLegacyDemoMatch(CricketMatch demo, Team india, Team australia) {
        predictionScoreRepository.deleteByMatchId("demo");
        predictionRepository.deleteByMatchId("demo");
        commentaryRepository.deleteByMatchId("demo");
        ballRepository.deleteByMatchId("demo");
        chatMessageRepository.deleteByMatchId("demo");
        inningsRepository.deleteByMatchId("demo");

        demo.setTitle("India vs Australia");
        demo.setVenue("Melbourne Cricket Ground (MCG)");
        demo.setFormat("T" + demoMaxOvers);
        demo.setMaxOvers(demoMaxOvers);
        demo.setStatus(MatchStatus.LIVE);
        demo.setTeamAId(india.getId());
        demo.setTeamBId(australia.getId());
        demo.setCurrentCycle(1);
        demo.setCurrentInnings(1);
        demo.setLastSeq(0);
        demo.setResultText(null);
        matchRepository.saveAndFlush(demo);

        createInitialInnings("demo", india.getId(), australia.getId());
    }

    private void createInitialInnings(String matchId, String battingTeamId, String bowlingTeamId) {
        Innings innings = new Innings();
        innings.setMatchId(matchId);
        innings.setCycleNumber(1);
        innings.setInningsNumber(1);
        innings.setBattingTeamId(battingTeamId);
        innings.setBowlingTeamId(bowlingTeamId);
        inningsRepository.save(innings);
    }

    private void seedSquad(String teamId, List<SeedPlayer> players) {
        for (SeedPlayer sp : players) {
            Player existing = playerRepository.findByTeamIdAndOrderIdx(teamId, sp.orderIdx()).orElse(null);
            if (existing == null) {
                Player p = new Player();
                p.setTeamId(teamId);
                p.setName(sp.name());
                p.setRole(sp.role());
                p.setOrderIdx(sp.orderIdx());
                playerRepository.save(p);
            } else if (!sp.name().equals(existing.getName()) || !sp.role().equals(existing.getRole())) {
                existing.setName(sp.name());
                existing.setRole(sp.role());
                playerRepository.save(existing);
            }
        }
    }
}

package com.krikbuzz.model;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "balls", uniqueConstraints = {
    @UniqueConstraint(name = "uq_balls_match_seq", columnNames = {"match_id", "seq"})
})
public class Ball {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber = 1;

    @Column(nullable = false)
    private int seq;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "ball_number", nullable = false)
    private int ballNumber;

    @Column(name = "is_legal", nullable = false)
    private boolean legal = true;

    @Column(nullable = false)
    private int runs;

    @Column(name = "batsman_runs", nullable = false)
    private int batsmanRuns;

    @Column(name = "extra_runs", nullable = false)
    private int extraRuns;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "extra_type", nullable = false, length = 20)
    private ExtraType extraType = ExtraType.NONE;

    @Column(nullable = false)
    private boolean wicket;

    @Column(name = "wicket_type", length = 40)
    private String wicketType;

    @Column(name = "dismissed_name", length = 120)
    private String dismissedName;

    @Column(name = "batter_name", nullable = false, length = 120)
    private String batterName;

    @Column(name = "non_striker_name", nullable = false, length = 120)
    private String nonStrikerName;

    @Column(name = "bowler_name", nullable = false, length = 120)
    private String bowlerName;

    @Column(name = "batting_team", nullable = false, length = 120)
    private String battingTeam;

    @Column(name = "bowling_team", nullable = false, length = 120)
    private String bowlingTeam;

    @Column(name = "team_runs", nullable = false)
    private int teamRuns;

    @Column(name = "team_wickets", nullable = false)
    private int teamWickets;

    @Column(name = "team_legal_balls", nullable = false)
    private int teamLegalBalls;

    @Column(name = "commentary_text", columnDefinition = "TEXT")
    private String commentaryText;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID().toString();
        if (this.createdAt == null) this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getCycleNumber() { return cycleNumber; }
    public void setCycleNumber(int cycleNumber) { this.cycleNumber = cycleNumber; }
    public int getSeq() { return seq; }
    public void setSeq(int seq) { this.seq = seq; }
    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public int getBallNumber() { return ballNumber; }
    public void setBallNumber(int ballNumber) { this.ballNumber = ballNumber; }
    public boolean isLegal() { return legal; }
    public void setLegal(boolean legal) { this.legal = legal; }
    public int getRuns() { return runs; }
    public void setRuns(int runs) { this.runs = runs; }
    public int getBatsmanRuns() { return batsmanRuns; }
    public void setBatsmanRuns(int batsmanRuns) { this.batsmanRuns = batsmanRuns; }
    public int getExtraRuns() { return extraRuns; }
    public void setExtraRuns(int extraRuns) { this.extraRuns = extraRuns; }
    public ExtraType getExtraType() { return extraType; }
    public void setExtraType(ExtraType extraType) { this.extraType = extraType; }
    public boolean isWicket() { return wicket; }
    public void setWicket(boolean wicket) { this.wicket = wicket; }
    public String getWicketType() { return wicketType; }
    public void setWicketType(String wicketType) { this.wicketType = wicketType; }
    public String getDismissedName() { return dismissedName; }
    public void setDismissedName(String dismissedName) { this.dismissedName = dismissedName; }
    public String getBatterName() { return batterName; }
    public void setBatterName(String batterName) { this.batterName = batterName; }
    public String getNonStrikerName() { return nonStrikerName; }
    public void setNonStrikerName(String nonStrikerName) { this.nonStrikerName = nonStrikerName; }
    public String getBowlerName() { return bowlerName; }
    public void setBowlerName(String bowlerName) { this.bowlerName = bowlerName; }
    public String getBattingTeam() { return battingTeam; }
    public void setBattingTeam(String battingTeam) { this.battingTeam = battingTeam; }
    public String getBowlingTeam() { return bowlingTeam; }
    public void setBowlingTeam(String bowlingTeam) { this.bowlingTeam = bowlingTeam; }
    public int getTeamRuns() { return teamRuns; }
    public void setTeamRuns(int teamRuns) { this.teamRuns = teamRuns; }
    public int getTeamWickets() { return teamWickets; }
    public void setTeamWickets(int teamWickets) { this.teamWickets = teamWickets; }
    public int getTeamLegalBalls() { return teamLegalBalls; }
    public void setTeamLegalBalls(int teamLegalBalls) { this.teamLegalBalls = teamLegalBalls; }
    public String getCommentaryText() { return commentaryText; }
    public void setCommentaryText(String commentaryText) { this.commentaryText = commentaryText; }
    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}

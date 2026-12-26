package com.krikbuzz.model;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "prediction_scores")
public class PredictionScore {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "prediction_id", nullable = false, unique = true, length = 36)
    private String predictionId;

    @Column(name = "user_id", nullable = false, length = 36)
    private String userId;

    @Column(name = "match_id", nullable = false, length = 64)
    private String matchId;

    @Column(name = "cycle_number", nullable = false)
    private int cycleNumber = 1;

    @Column(name = "innings_number", nullable = false)
    private int inningsNumber;

    @Column(name = "over_number", nullable = false)
    private int overNumber;

    @Column(name = "actual_runs", nullable = false)
    private int actualRuns;

    @Column(name = "actual_bucket", nullable = false, length = 20)
    private String actualBucket;

    @Column(name = "points_awarded", nullable = false)
    private int pointsAwarded;

    @Column(name = "is_exact", nullable = false)
    private boolean exact;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void onCreate() {
        if (this.id == null) this.id = UUID.randomUUID().toString();
        if (this.createdAt == null) this.createdAt = Instant.now();
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getPredictionId() { return predictionId; }
    public void setPredictionId(String predictionId) { this.predictionId = predictionId; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getMatchId() { return matchId; }
    public void setMatchId(String matchId) { this.matchId = matchId; }
    public int getCycleNumber() { return cycleNumber; }
    public void setCycleNumber(int cycleNumber) { this.cycleNumber = cycleNumber; }
    public int getInningsNumber() { return inningsNumber; }
    public void setInningsNumber(int inningsNumber) { this.inningsNumber = inningsNumber; }
    public int getOverNumber() { return overNumber; }
    public void setOverNumber(int overNumber) { this.overNumber = overNumber; }
    public int getActualRuns() { return actualRuns; }
    public void setActualRuns(int actualRuns) { this.actualRuns = actualRuns; }
    public String getActualBucket() { return actualBucket; }
    public void setActualBucket(String actualBucket) { this.actualBucket = actualBucket; }
    public int getPointsAwarded() { return pointsAwarded; }
    public void setPointsAwarded(int pointsAwarded) { this.pointsAwarded = pointsAwarded; }
    public boolean isExact() { return exact; }
    public void setExact(boolean exact) { this.exact = exact; }
    public Instant getCreatedAt() { return createdAt; }
}

package com.krikbuzz.dto;

import java.util.Map;

public record BallEventDto(
    String type,
    int seq,
    String matchId,
    int cycleNumber,
    int innings,
    int over,
    int ball,
    boolean isLegal,
    int runs,
    int batsmanRuns,
    Map<String, Object> extras,
    int extraRuns,
    String extraType,
    boolean wicket,
    String wicketType,
    String dismissedName,
    String batterName,
    String nonStrikerName,
    String bowlerName,
    String battingTeam,
    String bowlingTeam,
    Map<String, Object> totalScore,
    int teamRuns,
    int teamWickets,
    int teamLegalBalls,
    String oversDisplay,
    double runRate,
    String commentary,
    String createdAt
) {}

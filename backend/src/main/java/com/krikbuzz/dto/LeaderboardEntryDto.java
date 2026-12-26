package com.krikbuzz.dto;

import java.util.List;

public record LeaderboardEntryDto(
    int rank,
    String userId,
    String name,
    int totalPoints,
    int correctPredictions,
    int totalPredictions,
    double accuracy,
    int streak,
    List<Integer> recentPoints
) {}

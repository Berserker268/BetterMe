package com.betterme.rewards.dto;

public record LeaderboardEntryResponse(
        int rank,
        Long userId,
        String name,
        String initials,
        String photoUrl,
        int totalXp,
        int level,
        int currentStreak,
        int longestStreak,
        boolean currentUser
) {}

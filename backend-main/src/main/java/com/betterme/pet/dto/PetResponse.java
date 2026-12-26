package com.betterme.pet.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PetResponse(
        Long id,
        String name,
        String stage,
        int stageOrder,
        String stageTitle,
        String stageTagline,
        String nextStage,
        String nextStageTitle,
        Integer nextStageMinXp,
        int currentXp,
        int level,
        int stageXpEarned,
        int stageXpRequired,
        int stageProgressPercent,
        boolean maxStage,
        int health,
        String mood,
        String moodLabel,
        String moodMessage,
        int currentStreak,
        int longestStreak,
        long completedGoals,
        long journalEntries,
        int totalInteractions,
        boolean interactedToday,
        LocalDate lastInteractedDate,
        String lastInteractionType,
        LocalDateTime lastInteractedAt,
        String message,
        List<StageMilestone> milestones
) {
    public record StageMilestone(
            String stage,
            int order,
            String title,
            String tagline,
            int minXp,
            boolean reached,
            boolean current
    ) {}
}

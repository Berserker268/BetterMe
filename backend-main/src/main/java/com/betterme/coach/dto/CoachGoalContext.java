package com.betterme.coach.dto;

public record CoachGoalContext(
        String title,
        String description,
        int progress,
        String status,
        String deadline
) {
}
package com.betterme.coach.dto;

import java.time.format.DateTimeFormatter;

import com.betterme.coach.model.CoachMessage;

public record CoachMessageView(
        Long id,
        String role,
        String content,
        String timestamp
) {
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("MMM d, h:mm a");

    public static CoachMessageView from(CoachMessage message) {
        String formatted = message.getCreatedAt() != null
                ? message.getCreatedAt().format(TIME_FMT)
                : "";
        return new CoachMessageView(
                message.getId(),
                message.getRole(),
                message.getContent(),
                formatted
        );
    }
}
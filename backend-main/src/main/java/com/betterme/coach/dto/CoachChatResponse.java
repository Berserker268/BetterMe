package com.betterme.coach.dto;

public record CoachChatResponse(
        String persona,
        CoachMessageView userMessage,
        CoachMessageView assistantMessage
) {
}
package com.betterme.rewards.dto;

import java.time.LocalDateTime;

public class SentInvitationResponse {

    private final Long id;
    private final String recipientName;
    private final String recipientEmail;
    private final String status;
    private final LocalDateTime createdAt;

    public SentInvitationResponse(
            Long id,
            String recipientName,
            String recipientEmail,
            String status,
            LocalDateTime createdAt) {

        this.id = id;
        this.recipientName = recipientName;
        this.recipientEmail = recipientEmail;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

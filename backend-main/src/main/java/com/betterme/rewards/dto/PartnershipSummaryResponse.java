package com.betterme.rewards.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class PartnershipSummaryResponse {

    private final Long partnershipId;
    private final String partnerName;
    private final String partnerEmail;
    private final String status;
    private final LocalDateTime startedAt;
    private final LocalDateTime endedAt;
    private final boolean endedByCurrentUser;
    private final Integer currentStreak;
    private final Integer longestStreak;
    private final LocalDate lastCheckInDate;

    public PartnershipSummaryResponse(
            Long partnershipId,
            String partnerName,
            String partnerEmail,
            String status,
            LocalDateTime startedAt,
            LocalDateTime endedAt,
            boolean endedByCurrentUser,
            Integer currentStreak,
            Integer longestStreak,
            LocalDate lastCheckInDate) {

        this.partnershipId = partnershipId;
        this.partnerName = partnerName;
        this.partnerEmail = partnerEmail;
        this.status = status;
        this.startedAt = startedAt;
        this.endedAt = endedAt;
        this.endedByCurrentUser = endedByCurrentUser;
        this.currentStreak = currentStreak;
        this.longestStreak = longestStreak;
        this.lastCheckInDate = lastCheckInDate;
    }

    public Long getPartnershipId() {
        return partnershipId;
    }

    public String getPartnerName() {
        return partnerName;
    }

    public String getPartnerEmail() {
        return partnerEmail;
    }

    public String getStatus() {
        return status;
    }

    public LocalDateTime getStartedAt() {
        return startedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public boolean isEndedByCurrentUser() {
        return endedByCurrentUser;
    }

    public Integer getCurrentStreak() {
        return currentStreak;
    }

    public Integer getLongestStreak() {
        return longestStreak;
    }

    public LocalDate getLastCheckInDate() {
        return lastCheckInDate;
    }
}

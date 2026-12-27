package com.betterme.rewards.dto;

import java.time.LocalDate;

public class SharedCheckInResponse {

    private Integer currentStreak;
    private Integer longestStreak;
    private LocalDate lastCheckInDate;
    private boolean requesterCheckedIn;
    private boolean recipientCheckedIn;
    private boolean bothCheckedIn;

    public SharedCheckInResponse(
            Integer currentStreak,
            Integer longestStreak,
            LocalDate lastCheckInDate,
            boolean requesterCheckedIn,
            boolean recipientCheckedIn) {

        this.currentStreak = currentStreak;
        this.longestStreak = longestStreak;
        this.lastCheckInDate = lastCheckInDate;
        this.requesterCheckedIn = requesterCheckedIn;
        this.recipientCheckedIn = recipientCheckedIn;
        this.bothCheckedIn =
                requesterCheckedIn && recipientCheckedIn;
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

    public boolean isRequesterCheckedIn() {
        return requesterCheckedIn;
    }

    public boolean isRecipientCheckedIn() {
        return recipientCheckedIn;
    }

    public boolean isBothCheckedIn() {
        return bothCheckedIn;
    }
}
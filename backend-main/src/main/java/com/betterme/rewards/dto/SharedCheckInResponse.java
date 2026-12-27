package com.betterme.rewards.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class SharedCheckInResponse {

    private final Long partnershipId;
    private final String partnershipStatus;
    private final LocalDate checkInDate;
    private final Integer currentStreak;
    private final Integer longestStreak;
    private final LocalDate lastCheckInDate;
    private final boolean requesterCheckedIn;
    private final boolean recipientCheckedIn;
    private final boolean bothCheckedIn;
    private final boolean viewerCheckedIn;
    private final LocalDateTime viewerCheckedInAt;
    private final boolean partnerCheckedIn;
    private final LocalDateTime partnerCheckedInAt;
    private final Long partnerCheckInId;
    private final String partnerVerificationStatus;
    private final String partnerVerificationNote;

    public SharedCheckInResponse(
            Integer currentStreak,
            Integer longestStreak,
            LocalDate lastCheckInDate,
            boolean requesterCheckedIn,
            boolean recipientCheckedIn) {

        this(
                null,
                null,
                null,
                currentStreak,
                longestStreak,
                lastCheckInDate,
                requesterCheckedIn,
                recipientCheckedIn,
                false,
                null,
                false,
                null,
                null,
                null,
                null
        );
    }

    public SharedCheckInResponse(
            Long partnershipId,
            String partnershipStatus,
            LocalDate checkInDate,
            Integer currentStreak,
            Integer longestStreak,
            LocalDate lastCheckInDate,
            boolean requesterCheckedIn,
            boolean recipientCheckedIn,
            boolean viewerCheckedIn,
            LocalDateTime viewerCheckedInAt,
            boolean partnerCheckedIn,
            LocalDateTime partnerCheckedInAt) {

        this(
                partnershipId,
                partnershipStatus,
                checkInDate,
                currentStreak,
                longestStreak,
                lastCheckInDate,
                requesterCheckedIn,
                recipientCheckedIn,
                viewerCheckedIn,
                viewerCheckedInAt,
                partnerCheckedIn,
                partnerCheckedInAt,
                null,
                null,
                null
        );
    }

    public SharedCheckInResponse(
            Long partnershipId,
            String partnershipStatus,
            LocalDate checkInDate,
            Integer currentStreak,
            Integer longestStreak,
            LocalDate lastCheckInDate,
            boolean requesterCheckedIn,
            boolean recipientCheckedIn,
            boolean viewerCheckedIn,
            LocalDateTime viewerCheckedInAt,
            boolean partnerCheckedIn,
            LocalDateTime partnerCheckedInAt,
            Long partnerCheckInId,
            String partnerVerificationStatus,
            String partnerVerificationNote) {

        this.partnershipId = partnershipId;
        this.partnershipStatus = partnershipStatus;
        this.checkInDate = checkInDate;
        this.currentStreak = currentStreak;
        this.longestStreak = longestStreak;
        this.lastCheckInDate = lastCheckInDate;
        this.requesterCheckedIn = requesterCheckedIn;
        this.recipientCheckedIn = recipientCheckedIn;
        this.bothCheckedIn = requesterCheckedIn && recipientCheckedIn;
        this.viewerCheckedIn = viewerCheckedIn;
        this.viewerCheckedInAt = viewerCheckedInAt;
        this.partnerCheckedIn = partnerCheckedIn;
        this.partnerCheckedInAt = partnerCheckedInAt;
        this.partnerCheckInId = partnerCheckInId;
        this.partnerVerificationStatus = partnerVerificationStatus;
        this.partnerVerificationNote = partnerVerificationNote;
    }

    public Long getPartnershipId() {
        return partnershipId;
    }

    public String getPartnershipStatus() {
        return partnershipStatus;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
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

    public boolean isViewerCheckedIn() {
        return viewerCheckedIn;
    }

    public LocalDateTime getViewerCheckedInAt() {
        return viewerCheckedInAt;
    }

    public boolean isPartnerCheckedIn() {
        return partnerCheckedIn;
    }

    public LocalDateTime getPartnerCheckedInAt() {
        return partnerCheckedInAt;
    }

    public Long getPartnerCheckInId() {
        return partnerCheckInId;
    }

    public String getPartnerVerificationStatus() {
        return partnerVerificationStatus;
    }

    public String getPartnerVerificationNote() {
        return partnerVerificationNote;
    }
}
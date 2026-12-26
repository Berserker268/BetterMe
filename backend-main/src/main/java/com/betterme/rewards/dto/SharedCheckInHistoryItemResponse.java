package com.betterme.rewards.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class SharedCheckInHistoryItemResponse {

    private final LocalDate date;
    private final Long viewerCheckInId;
    private final boolean viewerCheckedIn;
    private final LocalDateTime viewerCheckedInAt;
    private final String viewerVerificationStatus;
    private final String viewerVerificationNote;
    private final Long partnerCheckInId;
    private final boolean partnerCheckedIn;
    private final LocalDateTime partnerCheckedInAt;
    private final String partnerVerificationStatus;
    private final String partnerVerificationNote;
    private final boolean bothCheckedIn;

    public SharedCheckInHistoryItemResponse(
            LocalDate date,
            boolean viewerCheckedIn,
            LocalDateTime viewerCheckedInAt,
            boolean partnerCheckedIn,
            LocalDateTime partnerCheckedInAt) {

        this(date, null, viewerCheckedIn, viewerCheckedInAt, null, null, null, partnerCheckedIn, partnerCheckedInAt, null, null);
    }

    public SharedCheckInHistoryItemResponse(
            LocalDate date,
            Long viewerCheckInId,
            boolean viewerCheckedIn,
            LocalDateTime viewerCheckedInAt,
            String viewerVerificationStatus,
            String viewerVerificationNote,
            Long partnerCheckInId,
            boolean partnerCheckedIn,
            LocalDateTime partnerCheckedInAt,
            String partnerVerificationStatus,
            String partnerVerificationNote) {

        this.date = date;
        this.viewerCheckInId = viewerCheckInId;
        this.viewerCheckedIn = viewerCheckedIn;
        this.viewerCheckedInAt = viewerCheckedInAt;
        this.viewerVerificationStatus = viewerVerificationStatus;
        this.viewerVerificationNote = viewerVerificationNote;
        this.partnerCheckInId = partnerCheckInId;
        this.partnerCheckedIn = partnerCheckedIn;
        this.partnerCheckedInAt = partnerCheckedInAt;
        this.partnerVerificationStatus = partnerVerificationStatus;
        this.partnerVerificationNote = partnerVerificationNote;
        this.bothCheckedIn = viewerCheckedIn && partnerCheckedIn;
    }

    public LocalDate getDate() { return date; }
    public Long getViewerCheckInId() { return viewerCheckInId; }
    public boolean isViewerCheckedIn() { return viewerCheckedIn; }
    public LocalDateTime getViewerCheckedInAt() { return viewerCheckedInAt; }
    public String getViewerVerificationStatus() { return viewerVerificationStatus; }
    public String getViewerVerificationNote() { return viewerVerificationNote; }
    public Long getPartnerCheckInId() { return partnerCheckInId; }
    public boolean isPartnerCheckedIn() { return partnerCheckedIn; }
    public LocalDateTime getPartnerCheckedInAt() { return partnerCheckedInAt; }
    public String getPartnerVerificationStatus() { return partnerVerificationStatus; }
    public String getPartnerVerificationNote() { return partnerVerificationNote; }
    public boolean isBothCheckedIn() { return bothCheckedIn; }
}


package com.betterme.rewards.model;

import com.betterme.user.User;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "accountability_partnerships")
public class AccountabilityPartnership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requester_id", nullable = false)
    private User requester;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recipient_id", nullable = false)
    private User recipient;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PartnershipStatus status = PartnershipStatus.PENDING;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime respondedAt;

    private LocalDateTime endedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ended_by_id")
    private User endedBy;

    @Column(name = "last_requester_missed_alert_date")
    private LocalDate lastRequesterMissedAlertDate;

    @Column(name = "last_recipient_missed_alert_date")
    private LocalDate lastRecipientMissedAlertDate;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public User getRequester() {
        return requester;
    }

    public void setRequester(User requester) {
        this.requester = requester;
    }

    public User getRecipient() {
        return recipient;
    }

    public void setRecipient(User recipient) {
        this.recipient = recipient;
    }

    public PartnershipStatus getStatus() {
        return status;
    }

    public void setStatus(PartnershipStatus status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getRespondedAt() {
        return respondedAt;
    }

    public void setRespondedAt(LocalDateTime respondedAt) {
        this.respondedAt = respondedAt;
    }

    public LocalDateTime getEndedAt() {
        return endedAt;
    }

    public void setEndedAt(LocalDateTime endedAt) {
        this.endedAt = endedAt;
    }

    public User getEndedBy() {
        return endedBy;
    }

    public void setEndedBy(User endedBy) {
        this.endedBy = endedBy;
    }

    public LocalDate getLastRequesterMissedAlertDate() {
        return lastRequesterMissedAlertDate;
    }

    public void setLastRequesterMissedAlertDate(LocalDate lastRequesterMissedAlertDate) {
        this.lastRequesterMissedAlertDate = lastRequesterMissedAlertDate;
    }

    public LocalDate getLastRecipientMissedAlertDate() {
        return lastRecipientMissedAlertDate;
    }

    public void setLastRecipientMissedAlertDate(LocalDate lastRecipientMissedAlertDate) {
        this.lastRecipientMissedAlertDate = lastRecipientMissedAlertDate;
    }
}

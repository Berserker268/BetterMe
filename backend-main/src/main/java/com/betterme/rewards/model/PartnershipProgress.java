package com.betterme.rewards.model;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "partnership_progress")
public class PartnershipProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partnership_id", nullable = false, unique = true)
    private AccountabilityPartnership partnership;

    private Integer currentStreak = 0;

    private Integer longestStreak = 0;

    private LocalDate lastCheckInDate;

    private LocalDate checkInDate;

    private boolean requesterCheckedIn = false;

    private boolean recipientCheckedIn = false;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public AccountabilityPartnership getPartnership() {
        return partnership;
    }

    public void setPartnership(AccountabilityPartnership partnership) {
        this.partnership = partnership;
    }

    public Integer getCurrentStreak() {
        return currentStreak;
    }

    public void setCurrentStreak(Integer currentStreak) {
        this.currentStreak = currentStreak;
    }

    public Integer getLongestStreak() {
        return longestStreak;
    }

    public void setLongestStreak(Integer longestStreak) {
        this.longestStreak = longestStreak;
    }

    public LocalDate getLastCheckInDate() {
        return lastCheckInDate;
    }

    public void setLastCheckInDate(LocalDate lastCheckInDate) {
        this.lastCheckInDate = lastCheckInDate;
    }
public LocalDate getCheckInDate() {
    return checkInDate;
}

public void setCheckInDate(LocalDate checkInDate) {
    this.checkInDate = checkInDate;
}
    public boolean isRequesterCheckedIn() {
        return requesterCheckedIn;
    }

    public void setRequesterCheckedIn(boolean requesterCheckedIn) {
        this.requesterCheckedIn = requesterCheckedIn;
    }

    public boolean isRecipientCheckedIn() {
        return recipientCheckedIn;
    }

    public void setRecipientCheckedIn(boolean recipientCheckedIn) {
        this.recipientCheckedIn = recipientCheckedIn;
    }
}
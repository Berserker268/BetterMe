package com.betterme.rewards.model;

import com.betterme.user.User;
import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "partnership_check_ins",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_partnership_checkin_user_day",
                columnNames = {"partnership_id", "user_id", "check_in_date"}
        ),
        indexes = @Index(
                name = "idx_partnership_checkins_partnership_date",
                columnList = "partnership_id, check_in_date"
        )
)
public class PartnershipCheckIn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "partnership_id", nullable = false)
    private AccountabilityPartnership partnership;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "check_in_date", nullable = false)
    private LocalDate checkInDate;

    @Column(name = "checked_in_at", nullable = false, updatable = false)
    private LocalDateTime checkedInAt;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", length = 20)
    private CheckInVerificationStatus verificationStatus = CheckInVerificationStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_id")
    private User verifiedBy;

    @Column(name = "verified_at")
    private LocalDateTime verifiedAt;

    @Column(name = "verification_note", length = 200)
    private String verificationNote;

    @PrePersist
    protected void onCreate() {
        if (checkedInAt == null) {
            checkedInAt = LocalDateTime.now();
        }
        if (verificationStatus == null) {
            verificationStatus = CheckInVerificationStatus.PENDING;
        }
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

    public User getUser() {
        return user;
    }

    public void setUser(User user) {
        this.user = user;
    }

    public LocalDate getCheckInDate() {
        return checkInDate;
    }

    public void setCheckInDate(LocalDate checkInDate) {
        this.checkInDate = checkInDate;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public void setCheckedInAt(LocalDateTime checkedInAt) {
        this.checkedInAt = checkedInAt;
    }

    public CheckInVerificationStatus getVerificationStatus() {
        return verificationStatus == null ? CheckInVerificationStatus.PENDING : verificationStatus;
    }

    public void setVerificationStatus(CheckInVerificationStatus verificationStatus) {
        this.verificationStatus = verificationStatus;
    }

    public User getVerifiedBy() {
        return verifiedBy;
    }

    public void setVerifiedBy(User verifiedBy) {
        this.verifiedBy = verifiedBy;
    }

    public LocalDateTime getVerifiedAt() {
        return verifiedAt;
    }

    public void setVerifiedAt(LocalDateTime verifiedAt) {
        this.verifiedAt = verifiedAt;
    }

    public String getVerificationNote() {
        return verificationNote;
    }

    public void setVerificationNote(String verificationNote) {
        this.verificationNote = verificationNote;
    }
}

package com.betterme.challenge;

import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "challenge_check_ins", uniqueConstraints = @UniqueConstraint(columnNames = {"member_id", "check_in_date"}))
public class ChallengeCheckIn {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "member_id") ChallengeMember member;
    @Column(name = "check_in_date", nullable = false) LocalDate date;
    @Column(nullable = false, length = 500) String note;
    @Column(nullable = false) boolean hasPhoto;
    Instant approvedAt;
    @ManyToOne(fetch = FetchType.LAZY) com.betterme.user.User approvedBy;
    @Column(nullable = false) Instant createdAt = Instant.now();
}

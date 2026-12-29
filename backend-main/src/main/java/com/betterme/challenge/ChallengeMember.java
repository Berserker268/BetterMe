package com.betterme.challenge;

import com.betterme.user.User;
import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "challenge_members", uniqueConstraints = @UniqueConstraint(columnNames = {"challenge_id", "user_id"}))
public class ChallengeMember {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "challenge_id") GroupChallenge challenge;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id") User user;
    @Column(nullable = false, length = 12) String status = "INVITED";
    LocalDate lastReminderDate;
    @Column(nullable = false) Instant invitedAt = Instant.now();
    public Long memberId() { return id; }
    public Long badgeId() { return challenge.badge.getId(); }
}

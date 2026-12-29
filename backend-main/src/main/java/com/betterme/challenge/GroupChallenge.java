package com.betterme.challenge;

import com.betterme.user.User;
import com.betterme.rewards.model.Badge;
import jakarta.persistence.*;
import java.time.*;

@Entity
@Table(name = "group_challenges")
public class GroupChallenge {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) User creator;
    @Column(nullable = false, length = 100) String title;
    @Column(nullable = false, length = 1000) String description;
    @Column(nullable = false) LocalDate startDate;
    @Column(nullable = false) int durationDays;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) Badge badge;
    @Column(nullable = false) boolean finished;
    @Column(nullable = false) Instant createdAt = Instant.now();
    LocalDate endDate() { return startDate.plusDays(durationDays - 1L); }
}

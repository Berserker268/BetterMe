package com.betterme.challenge;

import jakarta.persistence.*;

@Entity
@Table(name = "challenge_photos")
public class ChallengePhoto {
    @Id Long id;
    @MapsId @OneToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "check_in_id") ChallengeCheckIn checkIn;
    @Column(nullable = false, columnDefinition = "bytea") byte[] data;
}

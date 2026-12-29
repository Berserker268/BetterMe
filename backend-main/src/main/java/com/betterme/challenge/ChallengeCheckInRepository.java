package com.betterme.challenge;

import org.springframework.data.jpa.repository.*;
import java.time.LocalDate;
import java.util.*;

public interface ChallengeCheckInRepository extends JpaRepository<ChallengeCheckIn, Long> {
    @EntityGraph(attributePaths = {"member", "member.user"})
    List<ChallengeCheckIn> findByMemberChallengeIdOrderByDateDescCreatedAtDesc(Long challenge);
    boolean existsByMemberIdAndDate(Long member, LocalDate date);
    @EntityGraph(attributePaths = {"member", "member.user"})
    Optional<ChallengeCheckIn> findByIdAndMemberChallengeId(Long id, Long challenge);
    long countByMemberId(Long member);
    long countByMemberIdAndApprovedAtIsNotNull(Long member);
    boolean existsByMemberIdAndDateAndApprovedAtIsNotNull(Long member, LocalDate date);
    @Query("select c.date, count(c) from ChallengeCheckIn c where c.approvedAt is not null and c.member.user.id = :user and c.date between :from and :to group by c.date")
    List<Object[]> daily(Long user, LocalDate from, LocalDate to);
}

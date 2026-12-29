package com.betterme.challenge;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
import java.time.LocalDate;
import java.util.*;

public interface ChallengeRepository extends JpaRepository<GroupChallenge, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from GroupChallenge c where c.id = :id")
    Optional<GroupChallenge> lock(Long id);

    @Query("select m.challenge from ChallengeMember m where m.user.id = :user and m.status <> 'DECLINED' order by m.challenge.createdAt desc")
    List<GroupChallenge> forUser(Long user, Pageable page);

    @Query("select c.id from GroupChallenge c where c.finished = false and c.startDate <= :today order by c.id")
    List<Long> due(LocalDate today);
}

package com.betterme.challenge;

import org.springframework.data.jpa.repository.*;
import java.util.*;

public interface ChallengeMemberRepository extends JpaRepository<ChallengeMember, Long> {
    Optional<ChallengeMember> findByChallengeIdAndUserId(Long challenge, Long user);
    @EntityGraph(attributePaths = {"challenge", "challenge.badge"})
    List<ChallengeMember> findByUserIdAndStatusIn(Long user, Collection<String> statuses);
    @EntityGraph(attributePaths = "user")
    List<ChallengeMember> findByChallengeIdOrderById(Long challenge);
}

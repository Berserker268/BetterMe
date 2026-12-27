
package com.betterme.rewards.repository;

import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipStatus;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountabilityPartnershipRepository
        extends JpaRepository<AccountabilityPartnership, Long> {

    List<AccountabilityPartnership> findByRecipientIdAndStatus(
            Long recipientId,
            PartnershipStatus status
    );

    List<AccountabilityPartnership> findByRequesterIdAndStatus(
            Long requesterId,
            PartnershipStatus status
    );
    List<AccountabilityPartnership> findByRequesterIdAndStatusOrRecipientIdAndStatus(
        Long requesterId,
        PartnershipStatus requesterStatus,
        Long recipientId,
        PartnershipStatus recipientStatus
);

    Optional<AccountabilityPartnership> findByIdAndRecipientId(
            Long id,
            Long recipientId
    );

    boolean existsByRequesterIdAndRecipientIdAndStatus(
            Long requesterId,
            Long recipientId,
            PartnershipStatus status
    );
}


package com.betterme.rewards.repository;

import com.betterme.rewards.model.AccountabilityPartnership;
import com.betterme.rewards.model.PartnershipStatus;
import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface AccountabilityPartnershipRepository
        extends JpaRepository<AccountabilityPartnership, Long> {

    List<AccountabilityPartnership> findByRecipientIdAndStatus(
            Long recipientId,
            PartnershipStatus status
    );

    List<AccountabilityPartnership> findByRecipientIdAndStatusOrderByCreatedAtDescIdDesc(
            Long recipientId,
            PartnershipStatus status
    );

    List<AccountabilityPartnership> findByRequesterIdAndStatus(
            Long requesterId,
            PartnershipStatus status
    );

    List<AccountabilityPartnership> findByRequesterIdAndStatusOrderByCreatedAtDescIdDesc(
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

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM AccountabilityPartnership p WHERE p.id = :id")
    Optional<AccountabilityPartnership> findByIdForUpdate(@Param("id") Long id);

    @Query("""
            SELECT COUNT(p) > 0
            FROM AccountabilityPartnership p
            WHERE p.status = com.betterme.rewards.model.PartnershipStatus.ACCEPTED
              AND (p.requester.id = :userId OR p.recipient.id = :userId)
            """)
    boolean hasAcceptedPartnership(@Param("userId") Long userId);

    @Query("""
            SELECT p
            FROM AccountabilityPartnership p
            WHERE p.status = com.betterme.rewards.model.PartnershipStatus.PENDING
              AND p.id <> :acceptedId
              AND (p.requester.id IN :userIds OR p.recipient.id IN :userIds)
            """)
    List<AccountabilityPartnership> findOtherPendingForUsers(
            @Param("acceptedId") Long acceptedId,
            @Param("userIds") Collection<Long> userIds
    );

    @Query("""
            SELECT p
            FROM AccountabilityPartnership p
            WHERE p.status = :status
              AND (p.requester.id = :userId OR p.recipient.id = :userId)
            ORDER BY p.endedAt DESC, p.id DESC
            """)
    List<AccountabilityPartnership> findByUserAndStatusOrderByEndedAtDesc(
            @Param("userId") Long userId,
            @Param("status") PartnershipStatus status
    );

    List<AccountabilityPartnership> findByStatus(PartnershipStatus status);
}

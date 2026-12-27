package com.betterme.rewards.repository;

import com.betterme.rewards.model.PartnershipCheckIn;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface PartnershipCheckInRepository
        extends JpaRepository<PartnershipCheckIn, Long> {

    boolean existsByPartnershipIdAndUserIdAndCheckInDate(
            Long partnershipId,
            Long userId,
            LocalDate checkInDate
    );

    boolean existsByUserIdAndCheckInDate(
            Long userId,
            LocalDate checkInDate
    );

    Optional<PartnershipCheckIn> findByIdAndPartnershipId(
            Long id,
            Long partnershipId
    );

    List<PartnershipCheckIn> findByPartnershipIdAndCheckInDate(
            Long partnershipId,
            LocalDate checkInDate
    );

    @Query("""
            SELECT DISTINCT c.checkInDate
            FROM PartnershipCheckIn c
            WHERE c.partnership.id = :partnershipId
            ORDER BY c.checkInDate DESC
            """)
    List<LocalDate> findDistinctDatesByPartnershipIdDesc(
            @Param("partnershipId") Long partnershipId,
            Pageable pageable
    );

    List<PartnershipCheckIn> findByPartnershipIdAndCheckInDateInOrderByCheckInDateDescCheckedInAtAscIdAsc(
            Long partnershipId,
            Collection<LocalDate> checkInDates
    );

    long countByPartnershipId(Long partnershipId);
}

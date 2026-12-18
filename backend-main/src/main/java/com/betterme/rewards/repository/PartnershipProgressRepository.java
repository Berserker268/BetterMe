package com.betterme.rewards.repository;

import com.betterme.rewards.model.PartnershipProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PartnershipProgressRepository
        extends JpaRepository<PartnershipProgress, Long> {

    Optional<PartnershipProgress> findByPartnershipId(Long partnershipId);
    void deleteByPartnershipId(Long partnershipId);
}
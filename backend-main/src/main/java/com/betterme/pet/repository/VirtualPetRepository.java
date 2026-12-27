package com.betterme.pet.repository;

import com.betterme.pet.model.VirtualPet;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface VirtualPetRepository extends JpaRepository<VirtualPet, Long> {

    Optional<VirtualPet> findByUserId(Long userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM VirtualPet p WHERE p.user.id = :userId")
    Optional<VirtualPet> findByUserIdForUpdate(@Param("userId") Long userId);
}

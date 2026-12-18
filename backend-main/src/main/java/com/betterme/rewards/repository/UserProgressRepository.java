
package com.betterme.rewards.repository;

import com.betterme.rewards.model.UserProgress;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserProgressRepository
        extends JpaRepository<UserProgress, Long> {

    Optional<UserProgress> findByUserId(Long userId);

    @org.springframework.data.jpa.repository.Query("select p.id from UserProgress p where p.lastCheckInDate = :date and p.currentStreak > 0")
    java.util.List<Long> streaksAtRisk(java.time.LocalDate date);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("select p from UserProgress p join fetch p.user where p.id = :id")
    Optional<UserProgress> lockForWarning(Long id);
}

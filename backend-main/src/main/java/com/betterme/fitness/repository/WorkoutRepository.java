package com.betterme.fitness.repository;

import com.betterme.fitness.model.Workout;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;
import java.time.LocalDate;
import java.util.List;

public interface WorkoutRepository extends JpaRepository<Workout, Long> {
    boolean existsByUserIdAndPerformedOn(Long userId, LocalDate date);
    List<Workout> findTop3ByUserIdOrderByCreatedAtDescIdDesc(Long userId);
    Page<Workout> findByUserIdOrderByPerformedOnDescIdDesc(Long userId, Pageable pageable);

    @Query("select w from Workout w where w.user.id = :userId and w.performedOn between :from and :to")
    List<Workout> inRange(Long userId, LocalDate from, LocalDate to);

    long countByUserId(Long userId);
}

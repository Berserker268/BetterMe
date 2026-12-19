
package com.betterme.goal.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;

@Repository
public interface GoalRepository extends JpaRepository<Goal, Long> {
   @org.springframework.data.jpa.repository.Query("select avg(g.progress) from Goal g where g.user.id = :userId")
   Double averageProgress(Long userId);
   Optional<Goal> findFirstByUserIdAndStatusNotAndDeadlineIsNotNullOrderByDeadlineAscIdAsc(Long userId, GoalStatus status);
   long countByUserId(Long userId);
   long countByUserIdAndStatus(Long userId, GoalStatus status);
   Page<Goal> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);

   List<Goal> findByUserId(Long userId);

   Optional<Goal> findByIdAndUserId(Long id, Long userId);

   List<Goal> findByUserIdAndStatus(Long userId, GoalStatus status);

   List<Goal> findByUserIdAndTitleContainingIgnoreCase(
         Long userId, String title);
}

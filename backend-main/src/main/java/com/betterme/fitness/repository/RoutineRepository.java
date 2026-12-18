package com.betterme.fitness.repository;

import com.betterme.fitness.model.Routine;
import org.springframework.data.jpa.repository.*;
import java.util.List;

public interface RoutineRepository extends JpaRepository<Routine, Long> {
    @EntityGraph(attributePaths = "items")
    List<Routine> findByUserIdOrderByCreatedAtDescIdDesc(Long userId);

    boolean existsByUserIdAndNameIgnoreCase(Long userId, String name);
    long countByUserId(Long userId);
}

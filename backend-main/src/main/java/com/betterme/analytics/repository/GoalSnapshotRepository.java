package com.betterme.analytics.repository;

import com.betterme.analytics.model.GoalSnapshot;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface GoalSnapshotRepository extends JpaRepository<GoalSnapshot, Long> {
    Optional<GoalSnapshot> findByUserIdAndSnapshotDate(Long userId, LocalDate date);

    @Query("select s from GoalSnapshot s where s.user.id = :userId and s.snapshotDate between :from and :to order by s.snapshotDate")
    List<GoalSnapshot> inRange(Long userId, LocalDate from, LocalDate to);

    Optional<GoalSnapshot> findFirstByUserIdAndSnapshotDateLessThanOrderBySnapshotDateDesc(Long userId, LocalDate before);
}

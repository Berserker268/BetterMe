package com.betterme.analytics.service;

import com.betterme.analytics.model.GoalSnapshot;
import com.betterme.analytics.repository.GoalSnapshotRepository;
import com.betterme.goal.model.Goal;
import com.betterme.goal.model.GoalStatus;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.user.User;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.List;

/** Records how far along a user's goals are, once per user per day (goals keep no history of their own). */
@Service
public class GoalSnapshotService {
    private final GoalRepository goals;
    private final GoalSnapshotRepository snapshots;
    private final EntityManager entityManager;

    public GoalSnapshotService(GoalRepository goals, GoalSnapshotRepository snapshots, EntityManager entityManager) {
        this.goals = goals;
        this.snapshots = snapshots;
        this.entityManager = entityManager;
    }

    /** Creates or refreshes the snapshot for one user and day. Safe to call as often as you like. */
    @Transactional
    public void record(Long userId, LocalDate date) {
        User user = entityManager.find(User.class, userId, LockModeType.PESSIMISTIC_WRITE); // serialises same-user writes
        if (user == null) return;
        List<Goal> list = goals.findByUserId(userId);
        double sum = 0;
        int completed = 0;
        for (Goal g : list) {
            sum += g.getProgress() == null ? 0 : g.getProgress();
            if (g.getStatus() == GoalStatus.COMPLETED) completed++;
        }
        GoalSnapshot snapshot = snapshots.findByUserIdAndSnapshotDate(userId, date).orElseGet(() -> {
            GoalSnapshot created = new GoalSnapshot();
            created.setUser(user);
            created.setSnapshotDate(date);
            return created;
        });
        snapshot.setTotalGoals(list.size());
        snapshot.setCompletedGoals(completed);
        snapshot.setAvgProgress(list.isEmpty() ? null : Math.round(sum / list.size() * 10.0) / 10.0);
        snapshots.save(snapshot);
    }
}

package com.betterme.analytics.model;

import com.betterme.user.User;
import jakarta.persistence.*;
import java.time.LocalDate;

/**
 * One row per user per day: how far along the user's goals were. Goals themselves keep no history, so this is what
 * makes "goal progress this week vs last week" possible. avgProgress is null when the user had no goals that day.
 */
@Entity
@Table(name = "analytics_goal_snapshots",
        uniqueConstraints = @UniqueConstraint(name = "uk_analytics_goal_snapshot", columnNames = {"user_id", "snapshot_date"}))
public class GoalSnapshot {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id")
    private User user;
    @Column(name = "snapshot_date", nullable = false)
    private LocalDate snapshotDate;
    @Column(name = "avg_progress")
    private Double avgProgress;
    @Column(name = "total_goals", nullable = false)
    private int totalGoals;
    @Column(name = "completed_goals", nullable = false)
    private int completedGoals;

    public GoalSnapshot() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public LocalDate getSnapshotDate() { return snapshotDate; }
    public void setSnapshotDate(LocalDate snapshotDate) { this.snapshotDate = snapshotDate; }
    public Double getAvgProgress() { return avgProgress; }
    public void setAvgProgress(Double avgProgress) { this.avgProgress = avgProgress; }
    public int getTotalGoals() { return totalGoals; }
    public void setTotalGoals(int totalGoals) { this.totalGoals = totalGoals; }
    public int getCompletedGoals() { return completedGoals; }
    public void setCompletedGoals(int completedGoals) { this.completedGoals = completedGoals; }
}

package com.betterme.fitness.model;

import com.betterme.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "fitness_workouts", indexes = @Index(name = "idx_fitness_workout_user_date", columnList = "user_id,performed_on"))
public class Workout {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "user_id")
    private User user;
    @Column(nullable = false, length = 80)
    private String title;
    @Column(name = "performed_on", nullable = false)
    private LocalDate performedOn;
    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;
    @Column(length = 500)
    private String notes;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();
    @OneToMany(mappedBy = "workout", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC") @BatchSize(size = 20)
    private List<WorkoutEntry> entries = new ArrayList<>();

    public Workout() {}

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public LocalDate getPerformedOn() { return performedOn; }
    public void setPerformedOn(LocalDate performedOn) { this.performedOn = performedOn; }
    public int getDurationSeconds() { return durationSeconds; }
    public void setDurationSeconds(int durationSeconds) { this.durationSeconds = durationSeconds; }
    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }
    public Instant getCreatedAt() { return createdAt; }
    public List<WorkoutEntry> getEntries() { return entries; }
    public void addEntry(WorkoutEntry entry) { entry.setWorkout(this); entries.add(entry); }
}

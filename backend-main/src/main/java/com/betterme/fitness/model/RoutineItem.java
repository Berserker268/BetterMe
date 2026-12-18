package com.betterme.fitness.model;

import jakarta.persistence.*;

@Entity
@Table(name = "fitness_routine_items")
public class RoutineItem {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "routine_id")
    private Routine routine;
    @Column(name = "sort_order", nullable = false)
    private int position;
    @Column(name = "exercise_name", nullable = false, length = 120)
    private String exerciseName;
    @Column(name = "wger_id")
    private Long wgerId;
    @Column(nullable = false)
    private int sets;
    @Column(nullable = false)
    private int reps;
    @Column(name = "rest_seconds", nullable = false)
    private int restSeconds;

    public RoutineItem() {}

    public Long getId() { return id; }
    public Routine getRoutine() { return routine; }
    public void setRoutine(Routine routine) { this.routine = routine; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public String getExerciseName() { return exerciseName; }
    public void setExerciseName(String exerciseName) { this.exerciseName = exerciseName; }
    public Long getWgerId() { return wgerId; }
    public void setWgerId(Long wgerId) { this.wgerId = wgerId; }
    public int getSets() { return sets; }
    public void setSets(int sets) { this.sets = sets; }
    public int getReps() { return reps; }
    public void setReps(int reps) { this.reps = reps; }
    public int getRestSeconds() { return restSeconds; }
    public void setRestSeconds(int restSeconds) { this.restSeconds = restSeconds; }
}

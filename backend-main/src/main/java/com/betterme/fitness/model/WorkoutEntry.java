package com.betterme.fitness.model;

import jakarta.persistence.*;

@Entity
@Table(name = "fitness_workout_entries")
public class WorkoutEntry {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "workout_id")
    private Workout workout;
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
    @Column(name = "weight_kg")
    private Double weightKg;

    public WorkoutEntry() {}

    public Long getId() { return id; }
    public Workout getWorkout() { return workout; }
    public void setWorkout(Workout workout) { this.workout = workout; }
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
    public Double getWeightKg() { return weightKg; }
    public void setWeightKg(Double weightKg) { this.weightKg = weightKg; }
}

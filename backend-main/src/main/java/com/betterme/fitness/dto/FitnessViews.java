package com.betterme.fitness.dto;

import org.springframework.data.domain.Page;
import java.util.List;

public final class FitnessViews {
    private FitnessViews() {}

    // ---- wger exercise library
    public record Option(Long id, String name) {}
    public record Exercise(Long id, String name, String description, Option category, List<Option> equipment,
                           List<String> muscles, String imageUrl) {}
    public record Catalog(boolean available, String message, List<Option> categories, List<Option> equipment,
                          List<Exercise> items, int page, boolean hasNext, int total) {}
    public record StarterInfo(String key, String name, String description) {}

    // ---- routines
    public record DraftItem(Long wgerId, String name, int sets, int reps, int restSeconds) {}
    public record Draft(String name, List<DraftItem> items) {}
    public record Routine(Long id, String name, List<DraftItem> items) {}
    public record ItemInput(Long wgerId, String name, Integer sets, Integer reps, Integer restSeconds) {}

    // ---- workout log
    public record EntryView(Long wgerId, String name, int sets, int reps, Double weightKg) {}
    public record EntryInput(Long wgerId, String name, Integer sets, Integer reps, Double weightKg) {}
    public record Workout(Long id, String title, String date, int durationSeconds, String notes, List<EntryView> entries) {}
    public record DayStat(String date, String label, int workouts, int minutes, boolean today) {}
    /** Windows end today (inclusive). A streak is consecutive days with at least one workout. */
    public record Summary(int weekWorkouts, int weekMinutes, int monthWorkouts, int monthMinutes,
                          int streak, boolean streakCapped, boolean hasAnyWorkouts, List<DayStat> week) {}

    // ---- weather
    public record Advice(String verdict, String headline, List<String> reasons, List<String> ideas) {}
    public record Weather(boolean available, String message, String place, String country, double temperature,
                          double feelsLike, double windKmh, double precipitationMm, int rainChance,
                          String conditions, boolean day, Advice advice) {}

    public record Defaults(String city) {}

    public record PageView<T>(List<T> items, int page, boolean hasNext, long total) {
        public static <T> PageView<T> of(Page<T> page) {
            return new PageView<>(page.getContent(), page.getNumber(), page.hasNext(), page.getTotalElements());
        }
    }
}

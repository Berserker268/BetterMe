package com.betterme.analytics.service;

import java.util.List;

/**
 * The five things the analytics page tracks. A "level" metric (goal progress) is a state that is measured, so a week is
 * summed up by where it ended. Every other metric is a sum of what was done in the week.
 */
public record MetricDef(String key, String label, String unit, boolean level, String hint) {
    public static final List<MetricDef> ALL = List.of(
            new MetricDef("goals", "Goal progress", "%", true, "Average progress across your goals. It is recorded once a day, so history starts when you first open Analytics."),
            new MetricDef("focus", "Focus time", "min", false, "Minutes of focused work. Not connected yet: it appears as soon as the Focus feature's data is linked (see ANALYTICS.md)."),
            new MetricDef("workouts", "Workouts", "min", false, "Active minutes you logged in Fitness."),
            new MetricDef("prayers", "Prayers", "prayers", false, "Prayers you marked in the Prayer tracker. 35 is a full week."),
            new MetricDef("challenges", "Approved challenge check-ins", "check-ins", false, "Daily group challenge check-ins approved by another member. Each approved check-in earns 10 challenge points."));

    public static MetricDef of(String key) {
        for (MetricDef d : ALL) if (d.key().equals(key)) return d;
        return null;
    }
}

package com.betterme.analytics.service;

import java.time.LocalDate;
import java.util.Map;

/**
 * Where one metric's daily numbers come from. To connect a feature, expose a bean that implements this with the
 * metric's key ("goals", "focus", "workouts", "prayers" or "challenges"). A hand-written source always wins over the
 * config-driven fallback for the same key.
 */
public interface MetricSource {
    String key();

    /** Value per day for from..to inclusive, for one user. A day with no entry means nothing was recorded. */
    Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to);

    /** False when nothing is configured for this source. */
    default boolean configured() { return true; }

    /** False while a source is backing off after a failure (e.g. its table doesn't exist yet). */
    default boolean available() { return true; }

    /** True for config-driven sources, which a hand-written source for the same key replaces. */
    default boolean fallback() { return false; }
}

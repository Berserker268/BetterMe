package com.betterme.fitness.service;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.*;
import static com.betterme.fitness.dto.FitnessViews.*;

/**
 * Pure statistics logic.
 *   week  = the 7 days ending today (inclusive), month = the 30 days ending today.
 *   streak = consecutive days with at least one workout, counted back from today if today has one,
 *            otherwise from yesterday (an unfinished today doesn't reset it). Looks only inside the
 *            30-day window; streakCapped is true when it reaches the edge.
 * A day with no workout is "no workout logged", not a failure.
 */
public final class FitnessStatsCalculator {
    public static final int WEEK = 7;
    public static final int MONTH = 30;

    public record Session(LocalDate date, int seconds) {}

    private FitnessStatsCalculator() {}

    public static Summary summarize(LocalDate today, List<Session> sessions) {
        Map<LocalDate, int[]> byDay = new HashMap<>(); // [count, seconds]
        for (Session s : sessions) {
            int[] v = byDay.computeIfAbsent(s.date(), d -> new int[2]);
            v[0]++;
            v[1] += s.seconds();
        }
        LocalDate monthStart = today.minusDays(MONTH - 1L);
        int monthCount = 0, monthSeconds = 0;
        for (int i = 0; i < MONTH; i++) {
            int[] v = byDay.get(monthStart.plusDays(i));
            if (v != null) { monthCount += v[0]; monthSeconds += v[1]; }
        }
        List<DayStat> week = new ArrayList<>();
        int weekCount = 0, weekSeconds = 0;
        for (int i = WEEK - 1; i >= 0; i--) {
            LocalDate d = today.minusDays(i);
            int[] v = byDay.getOrDefault(d, new int[2]);
            weekCount += v[0];
            weekSeconds += v[1];
            week.add(new DayStat(d.toString(), d.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH),
                    v[0], minutes(v[1]), d.equals(today)));
        }
        LocalDate cursor = byDay.containsKey(today) ? today : today.minusDays(1);
        int streak = 0;
        boolean capped = false;
        while (true) {
            if (cursor.isBefore(monthStart)) { capped = streak > 0; break; }
            if (!byDay.containsKey(cursor)) break;
            streak++;
            cursor = cursor.minusDays(1);
        }
        return new Summary(weekCount, minutes(weekSeconds), monthCount, minutes(monthSeconds),
                streak, capped, monthCount > 0, List.copyOf(week));
    }

    public static int minutes(int seconds) { return (int) Math.round(seconds / 60.0); }
}

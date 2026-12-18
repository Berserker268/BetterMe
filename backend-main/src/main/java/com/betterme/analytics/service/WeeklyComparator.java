package com.betterme.analytics.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import static com.betterme.analytics.dto.AnalyticsViews.*;

/**
 * Pure week-over-week maths (no Spring, no database).
 *
 * Weeks run Monday to Sunday. A comparison is always "same days": with 3 days of this week done, it is set against the
 * first 3 days of last week, so a week in progress is never measured against a finished one.
 *
 * Sum metrics: a day with no data counts as 0. Level metrics (goal progress): values are levels already carried forward
 * by the data source, a missing day means "unknown", and the week is summed up by its last day so far.
 */
public final class WeeklyComparator {
    public static final int TREND_AVERAGE_DAYS = 7;

    private WeeklyComparator() {}

    public static LocalDate weekStart(LocalDate day) { return day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)); }

    public static Card compare(MetricDef def, boolean connected, Map<LocalDate, Double> values, LocalDate weekStart, int daysElapsed) {
        int k = Math.max(1, Math.min(7, daysElapsed));
        if (!connected) {
            return new Card(def.key(), def.label(), def.unit(), def.level(), false, null, null, null, null, "NONE", def.hint());
        }
        Double current, previous;
        if (def.level()) {
            current = values.get(weekStart.plusDays(k - 1L));
            previous = values.get(weekStart.minusDays(7).plusDays(k - 1L));
        } else {
            current = sum(values, weekStart, k);
            previous = sum(values, weekStart.minusDays(7), k);
        }
        Double change = current != null && previous != null ? round1(current - previous) : null;
        Double percent = !def.level() && change != null && previous > 0 ? round1(change / previous * 100.0) : null;
        String direction = change == null ? "NONE" : change > 0 ? "UP" : change < 0 ? "DOWN" : (isZero(current) && !def.level() ? "NONE" : "SAME");
        return new Card(def.key(), def.label(), def.unit(), def.level(), true,
                current == null ? null : round1(current), previous == null ? null : round1(previous),
                change, percent, direction, note(def, current, previous));
    }

    public static WeekSeries weekSeries(MetricDef def, boolean connected, Map<LocalDate, Double> values, LocalDate weekStart, LocalDate asOf) {
        List<String> labels = new ArrayList<>();
        List<Double> current = new ArrayList<>();
        List<Double> previous = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate day = weekStart.plusDays(i);
            labels.add(day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH));
            current.add(connected && !day.isAfter(asOf) ? daily(def, values, day) : null);
            previous.add(connected ? daily(def, values, day.minusDays(7)) : null);
        }
        return new WeekSeries(def.key(), List.copyOf(labels), current, previous);
    }

    public static TrendSeries trend(MetricDef def, boolean connected, Map<LocalDate, Double> values, LocalDate asOf, int rangeDays) {
        List<String> dates = new ArrayList<>();
        List<Double> series = new ArrayList<>();
        List<Double> average = new ArrayList<>();
        for (int i = rangeDays - 1; i >= 0; i--) {
            LocalDate day = asOf.minusDays(i);
            dates.add(day.toString());
            series.add(connected ? daily(def, values, day) : null);
            average.add(connected ? movingAverage(def, values, day) : null);
        }
        return new TrendSeries(def.key(), List.copyOf(dates), series, average);
    }

    /** Trailing average over the last 7 days ending on {@code day}. Level metrics ignore unknown days. */
    public static Double movingAverage(MetricDef def, Map<LocalDate, Double> values, LocalDate day) {
        double total = 0;
        int counted = 0;
        for (int i = 0; i < TREND_AVERAGE_DAYS; i++) {
            Double v = daily(def, values, day.minusDays(i));
            if (v != null) { total += v; counted++; }
        }
        return counted == 0 ? null : round1(total / counted);
    }

    private static Double daily(MetricDef def, Map<LocalDate, Double> values, LocalDate day) {
        Double v = values.get(day);
        if (def.level()) return v == null ? null : round1(v);
        return round1(v == null ? 0.0 : v);
    }

    private static Double sum(Map<LocalDate, Double> values, LocalDate from, int days) {
        double total = 0;
        for (int i = 0; i < days; i++) total += values.getOrDefault(from.plusDays(i), 0.0);
        return total;
    }

    private static String note(MetricDef def, Double current, Double previous) {
        if (def.level()) {
            if (current == null) return "No goals recorded yet.";
            if (previous == null) return "No earlier week to compare yet. Comparisons build up day by day.";
            return null;
        }
        if (isZero(current) && isZero(previous)) return "Nothing logged yet.";
        if (isZero(previous)) return "Nothing logged on the same days last week.";
        return null;
    }

    private static boolean isZero(Double v) { return v == null || v == 0.0; }

    public static Double round1(double v) { return Math.round(v * 10.0) / 10.0; }
}

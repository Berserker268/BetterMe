package com.betterme.analytics.dto;

import java.util.List;

public final class AnalyticsViews {
    private AnalyticsViews() {}

    /**
     * One metric's headline numbers. For sum metrics, current/previous are totals over the same days of the week
     * (this week so far vs the same days last week). For level metrics (goal progress) they are the level at the end of
     * those days. change/changePercent are null when there is nothing fair to compare. direction: UP, DOWN, SAME or NONE.
     */
    public record Card(String key, String label, String unit, boolean level, boolean connected,
                       Double current, Double previous, Double change, Double changePercent,
                       String direction, String note) {}

    /** Mon..Sun for the chosen week and the week before. current has nulls for days that haven't happened yet. */
    public record WeekSeries(String key, List<String> labels, List<Double> current, List<Double> previous) {}

    /** Daily values over the chosen range plus a trailing 7-day average. */
    public record TrendSeries(String key, List<String> dates, List<Double> values, List<Double> average) {}

    public record GoalItem(Long id, String title, int progress, String status, String deadline) {}
    public record GoalSummary(List<GoalItem> goals, int notStarted, int inProgress, int completed, Double averageProgress) {}

    public record Overview(String weekStart, String weekEnd, String asOf, int daysElapsed, boolean weekComplete,
                           int rangeDays, List<Card> cards, List<WeekSeries> weekCompare, List<TrendSeries> trends,
                           GoalSummary goals) {}

    public record ReportPrefs(boolean enabled, String timezone, String lastSentWeek, boolean mailConfigured, String schedule) {}
    public record ReportPreview(String subject, String text, String html) {}
}

package com.betterme.analytics.service;

import com.betterme.analytics.model.GoalSnapshot;
import com.betterme.analytics.repository.GoalSnapshotRepository;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Average goal progress per day, from the daily snapshots. The last known value is carried forward over days without a
 * snapshot, and days before the first snapshot are left out (unknown, not zero).
 */
@Component
public class GoalMetricSource implements MetricSource {
    private final GoalSnapshotRepository snapshots;
    public GoalMetricSource(GoalSnapshotRepository snapshots) { this.snapshots = snapshots; }

    @Override public String key() { return "goals"; }

    @Override
    public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) {
        Map<LocalDate, GoalSnapshot> byDay = new HashMap<>();
        List<GoalSnapshot> rows = snapshots.inRange(userId, from, to);
        for (GoalSnapshot s : rows) byDay.put(s.getSnapshotDate(), s);
        Double level = snapshots.findFirstByUserIdAndSnapshotDateLessThanOrderBySnapshotDateDesc(userId, from)
                .map(GoalSnapshot::getAvgProgress).orElse(null);
        Map<LocalDate, Double> out = new HashMap<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            GoalSnapshot s = byDay.get(day);
            if (s != null) level = s.getAvgProgress();
            if (level != null) out.put(day, level);
        }
        return out;
    }
}

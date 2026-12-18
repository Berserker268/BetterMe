package com.betterme.analytics.service;

import com.betterme.prayer.model.PrayerLog;
import com.betterme.prayer.repository.PrayerLogRepository;
import org.springframework.stereotype.Component;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/** Prayers marked per day, from the Prayer tracker. */
@Component
public class PrayerMetricSource implements MetricSource {
    private final PrayerLogRepository prayers;
    public PrayerMetricSource(PrayerLogRepository prayers) { this.prayers = prayers; }

    @Override public String key() { return "prayers"; }

    @Override
    public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) {
        Map<LocalDate, Double> out = new HashMap<>();
        for (PrayerLog row : prayers.inRange(userId, from, to)) out.merge(row.getPrayerDate(), 1.0, Double::sum);
        return out;
    }
}

package com.betterme.challenge;

import com.betterme.analytics.service.MetricSource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.*;

@Component
public class ChallengeMetricSource implements MetricSource {
    private final ChallengeCheckInRepository checkIns;
    public ChallengeMetricSource(ChallengeCheckInRepository checkIns) { this.checkIns = checkIns; }
    public String key() { return "challenges"; }
    @Transactional(readOnly = true)
    public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) {
        Map<LocalDate, Double> result = new TreeMap<>();
        for (Object[] row : checkIns.daily(userId, from, to)) result.put((LocalDate) row[0], ((Number) row[1]).doubleValue());
        return result;
    }
}

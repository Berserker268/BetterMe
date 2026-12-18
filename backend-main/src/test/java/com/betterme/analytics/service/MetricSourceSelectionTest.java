package com.betterme.analytics.service;

import com.betterme.analytics.repository.ReportPreferenceRepository;
import com.betterme.goal.repository.GoalRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.betterme.analytics.dto.AnalyticsViews.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** A feature can plug in its own MetricSource, and that beats the config-driven fallback for the same key. */
class MetricSourceSelectionTest {
    private static final LocalDate MON = LocalDate.of(2026, 11, 23);

    private static MetricSource source(String key, double value, boolean fallback, boolean configured) {
        return new MetricSource() {
            @Override public String key() { return key; }
            @Override public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) {
                Map<LocalDate, Double> m = new HashMap<>();
                m.put(MON, value);
                return m;
            }
            @Override public boolean fallback() { return fallback; }
            @Override public boolean configured() { return configured; }
        };
    }

    private Overview overviewWith(List<MetricSource> sources) {
        GoalRepository goals = mock(GoalRepository.class);
        when(goals.findByUserId(1L)).thenReturn(List.of());
        AnalyticsService service = new AnalyticsService(mock(UserRepository.class), goals, mock(GoalSnapshotService.class),
                mock(ReportPrefsService.class), mock(ReportPreferenceRepository.class), mock(WeeklyReportMailer.class),
                sources, "UTC", "https://x.test", "MONDAY", 8);
        User user = mock(User.class);
        when(user.getId()).thenReturn(1L);
        return service.compute(user, MON, MON, 1, 14);
    }

    private static Card card(Overview o, String key) {
        return o.cards().stream().filter(c -> c.key().equals(key)).findFirst().orElseThrow();
    }

    @Test
    void aHandWrittenSourceBeatsTheFallbackInEitherOrder() {
        MetricSource fallback = source("focus", 1.0, true, true);
        MetricSource custom = source("focus", 2.0, false, true);
        assertEquals(2.0, card(overviewWith(List.of(fallback, custom)), "focus").current(), 0.0001);
        assertEquals(2.0, card(overviewWith(List.of(custom, fallback)), "focus").current(), 0.0001);
    }

    @Test
    void aFallbackWorksOnItsOwn() {
        assertEquals(1.0, card(overviewWith(List.of(source("focus", 1.0, true, true))), "focus").current(), 0.0001);
    }

    @Test
    void anUnconfiguredOrMissingSourceIsShownAsNotConnected() {
        assertFalse(card(overviewWith(List.of(source("focus", 1.0, true, false))), "focus").connected());
        Overview none = overviewWith(List.of());
        assertFalse(card(none, "challenges").connected());
        assertEquals(5, none.cards().size());
    }

    @Test
    void aSourceThatThrowsIsShownAsNotConnected() {
        MetricSource broken = new MetricSource() {
            @Override public String key() { return "focus"; }
            @Override public Map<LocalDate, Double> daily(Long userId, LocalDate from, LocalDate to) { throw new IllegalStateException("boom"); }
        };
        assertFalse(card(overviewWith(List.of(broken)), "focus").connected());
    }
}

package com.betterme.analytics.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static com.betterme.analytics.dto.AnalyticsViews.*;
import static org.junit.jupiter.api.Assertions.*;

class WeeklyComparatorTest {
    private static final LocalDate MON = LocalDate.of(2026, 11, 23); // a Monday
    private static final MetricDef SUM = MetricDef.of("workouts");
    private static final MetricDef LEVEL = MetricDef.of("goals");

    private static Map<LocalDate, Double> values(Object... pairs) {
        Map<LocalDate, Double> m = new HashMap<>();
        for (int i = 0; i < pairs.length; i += 2) m.put((LocalDate) pairs[i], ((Number) pairs[i + 1]).doubleValue());
        return m;
    }

    @Test
    void weeksStartOnMonday() {
        assertEquals(MON, WeeklyComparator.weekStart(MON));
        assertEquals(MON, WeeklyComparator.weekStart(MON.plusDays(3)));
        assertEquals(MON, WeeklyComparator.weekStart(MON.plusDays(6)));
        assertEquals(MON.plusDays(7), WeeklyComparator.weekStart(MON.plusDays(7)));
    }

    @Test
    void comparesTheSameDaysOnly() {
        Map<LocalDate, Double> v = values(
                MON, 10, MON.plusDays(1), 20, MON.plusDays(2), 0, MON.plusDays(3), 99,            // Thursday must be ignored
                MON.minusDays(7), 5, MON.minusDays(6), 5, MON.minusDays(5), 10, MON.minusDays(4), 100);
        Card c = WeeklyComparator.compare(SUM, true, v, MON, 3);
        assertEquals(30.0, c.current(), 0.0001);
        assertEquals(20.0, c.previous(), 0.0001);
        assertEquals(10.0, c.change(), 0.0001);
        assertEquals(50.0, c.changePercent(), 0.0001);
        assertEquals("UP", c.direction());
        assertTrue(c.connected());
        assertNull(c.note());
    }

    @Test
    void aDropIsReportedPlainly() {
        Card c = WeeklyComparator.compare(SUM, true, values(MON, 10, MON.minusDays(7), 20), MON, 1);
        assertEquals(-10.0, c.change(), 0.0001);
        assertEquals(-50.0, c.changePercent(), 0.0001);
        assertEquals("DOWN", c.direction());
    }

    @Test
    void noChangeIsSame() {
        Card c = WeeklyComparator.compare(SUM, true, values(MON, 10, MON.minusDays(7), 10), MON, 1);
        assertEquals("SAME", c.direction());
        assertEquals(0.0, c.changePercent(), 0.0001);
    }

    @Test
    void activityAfterAnEmptyWeekHasNoPercent() {
        Card c = WeeklyComparator.compare(SUM, true, values(MON, 12), MON, 2);
        assertEquals(12.0, c.current(), 0.0001);
        assertEquals(0.0, c.previous(), 0.0001);
        assertNull(c.changePercent());
        assertEquals("UP", c.direction());
        assertEquals("Nothing logged on the same days last week.", c.note());
    }

    @Test
    void bothWeeksEmptyIsNotAChange() {
        Card c = WeeklyComparator.compare(SUM, true, new HashMap<>(), MON, 4);
        assertEquals("NONE", c.direction());
        assertEquals("Nothing logged yet.", c.note());
        assertNull(c.changePercent());
    }

    @Test
    void daysElapsedIsClamped() {
        Map<LocalDate, Double> v = values(MON, 1, MON.plusDays(6), 2);
        assertEquals(1.0, WeeklyComparator.compare(SUM, true, v, MON, 0).current(), 0.0001);
        assertEquals(3.0, WeeklyComparator.compare(SUM, true, v, MON, 9).current(), 0.0001);
    }

    @Test
    void levelMetricsCompareWhereTheWeekEnded() {
        Map<LocalDate, Double> v = values(MON.plusDays(2), 60, MON.minusDays(5), 50);
        Card c = WeeklyComparator.compare(LEVEL, true, v, MON, 3);
        assertEquals(60.0, c.current(), 0.0001);
        assertEquals(50.0, c.previous(), 0.0001);
        assertEquals(10.0, c.change(), 0.0001);
        assertNull(c.changePercent());
        assertEquals("UP", c.direction());
    }

    @Test
    void levelWithoutAnEarlierWeekSaysSo() {
        Card c = WeeklyComparator.compare(LEVEL, true, values(MON, 40), MON, 1);
        assertEquals(40.0, c.current(), 0.0001);
        assertNull(c.previous());
        assertNull(c.change());
        assertEquals("NONE", c.direction());
        assertTrue(c.note().contains("No earlier week"));
        assertEquals("No goals recorded yet.", WeeklyComparator.compare(LEVEL, true, new HashMap<>(), MON, 1).note());
    }

    @Test
    void unconnectedMetricsAreMarkedAndGetTheirHint() {
        Card c = WeeklyComparator.compare(MetricDef.of("focus"), false, new HashMap<>(), MON, 3);
        assertFalse(c.connected());
        assertNull(c.current());
        assertEquals("NONE", c.direction());
        assertEquals(MetricDef.of("focus").hint(), c.note());
    }

    @Test
    void weekSeriesHidesDaysThatHaveNotHappened() {
        Map<LocalDate, Double> v = values(MON, 4, MON.plusDays(2), 6, MON.minusDays(7), 1, MON.minusDays(1), 2);
        WeekSeries s = WeeklyComparator.weekSeries(SUM, true, v, MON, MON.plusDays(2)); // Wednesday
        assertEquals(7, s.labels().size());
        assertEquals("Mon", s.labels().get(0));
        assertEquals("Sun", s.labels().get(6));
        assertEquals(4.0, s.current().get(0), 0.0001);
        assertEquals(0.0, s.current().get(1), 0.0001);
        assertEquals(6.0, s.current().get(2), 0.0001);
        assertNull(s.current().get(3));
        assertNull(s.current().get(6));
        assertEquals(1.0, s.previous().get(0), 0.0001);
        assertEquals(2.0, s.previous().get(6), 0.0001);
        assertEquals(0.0, s.previous().get(3), 0.0001);
    }

    @Test
    void levelSeriesLeavesUnknownDaysEmpty() {
        WeekSeries s = WeeklyComparator.weekSeries(LEVEL, true, values(MON.plusDays(1), 55), MON, MON.plusDays(3));
        assertNull(s.current().get(0));
        assertEquals(55.0, s.current().get(1), 0.0001);
        assertNull(s.previous().get(0));
    }

    @Test
    void trendHasOneEntryPerDayEndingOnTheLastDay() {
        LocalDate asOf = MON.plusDays(4);
        TrendSeries t = WeeklyComparator.trend(SUM, true, values(asOf, 14), asOf, 14);
        assertEquals(14, t.dates().size());
        assertEquals(14, t.values().size());
        assertEquals(asOf.toString(), t.dates().get(13));
        assertEquals(asOf.minusDays(13).toString(), t.dates().get(0));
        assertEquals(14.0, t.values().get(13), 0.0001);
        assertEquals(0.0, t.values().get(12), 0.0001);
        assertEquals(2.0, t.average().get(13), 0.0001); // 14 over a 7-day window
    }

    @Test
    void averageOfALevelIgnoresUnknownDays() {
        Double avg = WeeklyComparator.movingAverage(LEVEL, values(MON, 40, MON.plusDays(1), 50), MON.plusDays(2));
        assertEquals(45.0, avg, 0.0001);
        assertNull(WeeklyComparator.movingAverage(LEVEL, new HashMap<>(), MON));
    }

    @Test
    void averagesAreRoundedToOneDecimal() {
        assertEquals(1.4, WeeklyComparator.movingAverage(SUM, values(MON, 10), MON), 0.0001);
        assertEquals(1.2, WeeklyComparator.round1(1.24), 0.0001);
    }

    @Test
    void unconnectedTrendIsAllEmpty() {
        TrendSeries t = WeeklyComparator.trend(MetricDef.of("challenges"), false, new HashMap<>(), MON, 14);
        assertEquals(14, t.values().size());
        assertTrue(t.values().stream().allMatch(x -> x == null));
        assertTrue(t.average().stream().allMatch(x -> x == null));
    }

    @Test
    void theFiveMetricsAreDefined() {
        assertEquals(5, MetricDef.ALL.size());
        assertTrue(MetricDef.of("goals").level());
        assertFalse(MetricDef.of("prayers").level());
        assertNull(MetricDef.of("nope"));
    }
}

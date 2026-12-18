package com.betterme.fitness.service;

import com.betterme.fitness.dto.FitnessViews.Summary;
import com.betterme.fitness.service.FitnessStatsCalculator.Session;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FitnessStatsCalculatorTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 11, 27);

    private static Session on(int daysAgo, int seconds) { return new Session(TODAY.minusDays(daysAgo), seconds); }

    @Test
    void emptyHistoryIsZeroAndNotFlagged() {
        Summary s = FitnessStatsCalculator.summarize(TODAY, List.of());
        assertEquals(0, s.weekWorkouts());
        assertEquals(0, s.weekMinutes());
        assertEquals(0, s.streak());
        assertFalse(s.hasAnyWorkouts());
        assertEquals(7, s.week().size());
        assertTrue(s.week().get(6).today());
        assertFalse(s.week().get(0).today());
    }

    @Test
    void severalWorkoutsInADayAreAddedUp() {
        Summary s = FitnessStatsCalculator.summarize(TODAY, List.of(on(0, 1800), on(0, 900)));
        assertEquals(2, s.weekWorkouts());
        assertEquals(45, s.weekMinutes());
        assertEquals(2, s.week().get(6).workouts());
        assertEquals(45, s.week().get(6).minutes());
        assertTrue(s.hasAnyWorkouts());
    }

    @Test
    void minutesRoundToTheNearestMinute() {
        assertEquals(1, FitnessStatsCalculator.minutes(89));
        assertEquals(2, FitnessStatsCalculator.minutes(90));
        assertEquals(0, FitnessStatsCalculator.minutes(0));
    }

    @Test
    void windowsEndToday() {
        Summary s = FitnessStatsCalculator.summarize(TODAY, List.of(on(6, 600), on(7, 600), on(29, 600), on(30, 600)));
        assertEquals(1, s.weekWorkouts());   // 6 days ago is the oldest day of the week window
        assertEquals(3, s.monthWorkouts());  // 29 days ago is the oldest day of the month window
        assertEquals(30, s.monthMinutes());
    }

    @Test
    void streakCountsConsecutiveDays() {
        assertEquals(3, FitnessStatsCalculator.summarize(TODAY, List.of(on(0, 600), on(1, 600), on(2, 600))).streak());
    }

    @Test
    void anUnfinishedTodayDoesNotResetTheStreak() {
        Summary s = FitnessStatsCalculator.summarize(TODAY, List.of(on(1, 600), on(2, 600)));
        assertEquals(2, s.streak());
        assertEquals(1, FitnessStatsCalculator.summarize(TODAY, List.of(on(1, 600))).streak());
    }

    @Test
    void aGapEndsTheStreak() {
        assertEquals(1, FitnessStatsCalculator.summarize(TODAY, List.of(on(0, 600), on(2, 600), on(3, 600))).streak());
        assertEquals(0, FitnessStatsCalculator.summarize(TODAY, List.of(on(2, 600))).streak());
    }

    @Test
    void streakIsCappedAtTheThirtyDayWindow() {
        List<Session> all = new ArrayList<>();
        for (int i = 0; i < 40; i++) all.add(on(i, 600));
        Summary s = FitnessStatsCalculator.summarize(TODAY, all);
        assertEquals(30, s.streak());
        assertTrue(s.streakCapped());
        assertFalse(FitnessStatsCalculator.summarize(TODAY, List.of(on(0, 600))).streakCapped());
    }
}

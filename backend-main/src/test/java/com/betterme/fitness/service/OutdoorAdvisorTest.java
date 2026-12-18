package com.betterme.fitness.service;

import com.betterme.fitness.dto.FitnessViews.Advice;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class OutdoorAdvisorTest {
    private static Advice advise(double feels, double precip, int code, double wind, boolean day, int chance) {
        return OutdoorAdvisor.advise(feels, precip, code, wind, day, chance);
    }

    @Test
    void mildDryCalmDayIsOutdoor() {
        Advice a = advise(22, 0, 0, 10, true, 5);
        assertEquals(OutdoorAdvisor.OUTDOOR, a.verdict());
        assertFalse(a.ideas().isEmpty());
        assertFalse(a.reasons().isEmpty());
    }

    @Test
    void thunderstormAndSnowMeanIndoor() {
        Advice storm = advise(22, 0, 95, 10, true, 5);
        assertEquals(OutdoorAdvisor.INDOOR, storm.verdict());
        assertTrue(storm.reasons().contains("Thunderstorms in the area"));
        assertEquals(OutdoorAdvisor.INDOOR, advise(0, 0, 73, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.INDOOR, advise(0, 0, 66, 5, true, 0).verdict());
    }

    @Test
    void rainingNowMeansIndoor() {
        assertEquals(OutdoorAdvisor.INDOOR, advise(22, 1.2, 61, 10, true, 20).verdict());
        assertEquals(OutdoorAdvisor.INDOOR, advise(22, 0.5, 3, 10, true, 0).verdict()); // 0.5 mm counts
        assertEquals(OutdoorAdvisor.OUTDOOR, advise(22, 0.4, 3, 10, true, 0).verdict());
    }

    @Test
    void rainChanceThresholds() {
        Advice high = advise(22, 0, 3, 10, true, 70);
        assertEquals(OutdoorAdvisor.INDOOR, high.verdict());
        assertTrue(high.reasons().get(0).contains("70%"));
        assertEquals(OutdoorAdvisor.INDOOR, advise(22, 0, 3, 10, true, 60).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(22, 0, 3, 10, true, 59).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(22, 0, 3, 10, true, 30).verdict());
        assertEquals(OutdoorAdvisor.OUTDOOR, advise(22, 0, 3, 10, true, 29).verdict());
    }

    @Test
    void temperatureThresholds() {
        assertEquals(OutdoorAdvisor.INDOOR, advise(40, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.INDOOR, advise(38, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(34, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(32, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.OUTDOOR, advise(31.9, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.OUTDOOR, advise(5.1, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(5, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(-4, 0, 0, 5, true, 0).verdict());
        assertEquals(OutdoorAdvisor.INDOOR, advise(-8, 0, 0, 5, true, 0).verdict());
    }

    @Test
    void windThresholds() {
        assertEquals(OutdoorAdvisor.INDOOR, advise(22, 0, 0, 50, true, 0).verdict());
        assertEquals(OutdoorAdvisor.INDOOR, advise(22, 0, 0, 45, true, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(22, 0, 0, 35, true, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(22, 0, 0, 30, true, 0).verdict());
        assertEquals(OutdoorAdvisor.OUTDOOR, advise(22, 0, 0, 29.9, true, 0).verdict());
    }

    @Test
    void darknessAndFogMeanCare() {
        assertEquals(OutdoorAdvisor.EITHER, advise(22, 0, 0, 5, false, 0).verdict());
        assertEquals(OutdoorAdvisor.EITHER, advise(22, 0, 45, 5, true, 0).verdict());
    }

    @Test
    void severeReasonsWinOverCautions() {
        Advice a = advise(34, 2.0, 63, 35, false, 80);
        assertEquals(OutdoorAdvisor.INDOOR, a.verdict());
        assertTrue(a.reasons().size() >= 1);
    }
}

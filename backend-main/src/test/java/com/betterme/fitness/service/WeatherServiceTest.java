package com.betterme.fitness.service;

import com.betterme.fitness.dto.FitnessViews.Weather;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** No Spring and no internet: port 1 refuses connections immediately. */
class WeatherServiceTest {
    private final WeatherService service = new WeatherService("http://127.0.0.1:1", "http://127.0.0.1:1", "Dhaka");

    @Test
    void failedCityLookupIsUnavailableWithNoAdvice() {
        Weather w = service.current("Dhaka", null, null);
        assertFalse(w.available());
        assertNotNull(w.message());
        assertNull(w.advice());
    }

    @Test
    void failedForecastForCoordinatesIsUnavailableToo() {
        Weather w = service.current(null, 23.7, 90.4);
        assertFalse(w.available());
        assertNull(w.advice());
    }

    @Test
    void knowsItsDefaultCity() {
        assertEquals("Dhaka", service.defaultCity());
    }
}

package com.betterme.fitness.service;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class WeatherMapperTest {
    private Map<String, Object> forecast(Map<String, Object> current, List<Object> chances) {
        Map<String, Object> body = new HashMap<>();
        if (current != null) body.put("current", current);
        if (chances != null) body.put("hourly", Map.of("precipitation_probability", chances));
        return body;
    }

    private Map<String, Object> current() {
        Map<String, Object> c = new HashMap<>();
        c.put("temperature_2m", 29.4);
        c.put("apparent_temperature", 33.1);
        c.put("precipitation", 0.0);
        c.put("weather_code", 2);
        c.put("wind_speed_10m", 12.5);
        c.put("is_day", 1);
        return c;
    }

    @Test
    void readsPlaceFromGeocodingResponse() {
        Map<String, Object> first = new HashMap<>();
        first.put("name", "Dhaka");
        first.put("country", "Bangladesh");
        first.put("latitude", 23.7104);
        first.put("longitude", 90.40744);
        WeatherMapper.Place p = WeatherMapper.parsePlace(Map.of("results", List.of(first)));
        assertNotNull(p);
        assertEquals("Dhaka", p.name());
        assertEquals("Bangladesh", p.country());
        assertEquals(23.7104, p.latitude(), 0.0001);
        assertEquals(90.40744, p.longitude(), 0.0001);
    }

    @Test
    void unknownCityOrBrokenResponseGivesNoPlace() {
        assertNull(WeatherMapper.parsePlace(null));
        assertNull(WeatherMapper.parsePlace(Map.of()));
        assertNull(WeatherMapper.parsePlace(Map.of("results", List.of())));
        assertNull(WeatherMapper.parsePlace(Map.of("results", List.of(Map.of("name", "X")))));
    }

    @Test
    void readsCurrentConditionsAndTheHighestRainChance() {
        WeatherMapper.Reading r = WeatherMapper.parseReading(forecast(current(), Arrays.asList(10, 55, null, 20)));
        assertNotNull(r);
        assertEquals(29.4, r.temperature(), 0.001);
        assertEquals(33.1, r.feelsLike(), 0.001);
        assertEquals(2, r.weatherCode());
        assertEquals(12.5, r.windKmh(), 0.001);
        assertTrue(r.day());
        assertEquals(55, r.rainChance());
    }

    @Test
    void missingOptionalFieldsFallBackSensibly() {
        Map<String, Object> c = new HashMap<>();
        c.put("temperature_2m", 20);
        WeatherMapper.Reading r = WeatherMapper.parseReading(forecast(c, null));
        assertNotNull(r);
        assertEquals(20.0, r.feelsLike(), 0.001);
        assertEquals(0, r.rainChance());
        assertEquals(0, r.weatherCode());
        assertTrue(r.day());
        Map<String, Object> night = current();
        night.put("is_day", 0);
        assertFalse(WeatherMapper.parseReading(forecast(night, new ArrayList<>())).day());
    }

    @Test
    void unusableForecastGivesNoReading() {
        assertNull(WeatherMapper.parseReading(null));
        assertNull(WeatherMapper.parseReading(new HashMap<>()));
        Map<String, Object> noTemp = current();
        noTemp.remove("temperature_2m");
        assertNull(WeatherMapper.parseReading(forecast(noTemp, null)));
    }

    @Test
    void describesWeatherCodes() {
        assertEquals("Clear sky", WeatherMapper.conditions(0));
        assertEquals("Rain", WeatherMapper.conditions(61));
        assertEquals("Thunderstorm", WeatherMapper.conditions(95));
        assertEquals("Unknown conditions", WeatherMapper.conditions(999));
    }
}

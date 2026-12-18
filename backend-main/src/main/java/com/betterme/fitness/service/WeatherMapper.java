package com.betterme.fitness.service;

import java.util.List;
import java.util.Map;

/** Reads Open-Meteo JSON (already parsed into Maps). Returns null when the response isn't usable. */
public final class WeatherMapper {
    public record Place(String name, String country, double latitude, double longitude) {}
    public record Reading(double temperature, double feelsLike, double precipitation, int weatherCode,
                          double windKmh, boolean day, int rainChance) {}

    private WeatherMapper() {}

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) { return o instanceof Map<?, ?> m ? (Map<String, Object>) m : null; }

    private static double num(Object o, double fallback) { return o instanceof Number n ? n.doubleValue() : fallback; }

    /** Geocoding API: {"results":[{"name","country","latitude","longitude"}]} */
    public static Place parsePlace(Map<String, Object> body) {
        if (body == null || !(body.get("results") instanceof List<?> results) || results.isEmpty()) return null;
        Map<String, Object> first = map(results.get(0));
        if (first == null || !(first.get("latitude") instanceof Number lat) || !(first.get("longitude") instanceof Number lon)) return null;
        String name = first.get("name") instanceof String s ? s : "";
        String country = first.get("country") instanceof String s ? s : "";
        return new Place(name, country, lat.doubleValue(), lon.doubleValue());
    }

    /** Forecast API: current{...} and hourly.precipitation_probability[] */
    public static Reading parseReading(Map<String, Object> body) {
        Map<String, Object> current = body == null ? null : map(body.get("current"));
        if (current == null || !(current.get("temperature_2m") instanceof Number temp)) return null;
        double feels = num(current.get("apparent_temperature"), temp.doubleValue());
        int rainChance = 0;
        Map<String, Object> hourly = map(body.get("hourly"));
        if (hourly != null && hourly.get("precipitation_probability") instanceof List<?> list) {
            for (Object o : list) if (o instanceof Number n) rainChance = Math.max(rainChance, (int) Math.round(n.doubleValue()));
        }
        return new Reading(temp.doubleValue(), feels, num(current.get("precipitation"), 0),
                (int) num(current.get("weather_code"), 0), num(current.get("wind_speed_10m"), 0),
                num(current.get("is_day"), 1) >= 1, Math.min(100, rainChance));
    }

    /** WMO weather interpretation codes used by Open-Meteo. */
    public static String conditions(int code) {
        if (code == 0) return "Clear sky";
        if (code == 1) return "Mostly clear";
        if (code == 2) return "Partly cloudy";
        if (code == 3) return "Overcast";
        if (code == 45 || code == 48) return "Fog";
        if (code >= 51 && code <= 55) return "Drizzle";
        if (code == 56 || code == 57) return "Freezing drizzle";
        if (code >= 61 && code <= 65) return "Rain";
        if (code == 66 || code == 67) return "Freezing rain";
        if (code >= 71 && code <= 77) return "Snow";
        if (code >= 80 && code <= 82) return "Rain showers";
        if (code == 85 || code == 86) return "Snow showers";
        if (code >= 95 && code <= 99) return "Thunderstorm";
        return "Unknown conditions";
    }
}

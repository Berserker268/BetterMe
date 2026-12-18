package com.betterme.fitness.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import static com.betterme.fitness.dto.FitnessViews.*;

/** Open-Meteo (no API key): geocodes a city, reads current conditions, and asks OutdoorAdvisor what to do. */
@Service
public class WeatherService {
    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final Duration CACHE_TTL = Duration.ofMinutes(10);
    private static final int CACHE_MAX = 300;
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_MAP = new ParameterizedTypeReference<>() {};
    private static final String CURRENT = "temperature_2m,apparent_temperature,precipitation,weather_code,wind_speed_10m,is_day";

    private record Cached(Weather value, Instant expiresAt) {}

    private final RestClient client;
    private final String forecastUrl;
    private final String geocodingUrl;
    private final String defaultCity;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    public WeatherService(@Value("${betterme.fitness.weather-base-url:https://api.open-meteo.com}") String weatherBase,
                          @Value("${betterme.fitness.geocoding-base-url:https://geocoding-api.open-meteo.com}") String geocodingBase,
                          @Value("${betterme.fitness.default-city:Dhaka}") String defaultCity) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(4));
        factory.setReadTimeout(Duration.ofSeconds(6));
        this.client = RestClient.builder().requestFactory(factory).build();
        this.forecastUrl = trim(weatherBase) + "/v1/forecast";
        this.geocodingUrl = trim(geocodingBase) + "/v1/search";
        this.defaultCity = defaultCity;
    }

    public String defaultCity() { return defaultCity; }

    private static String trim(String url) { return url.endsWith("/") ? url.substring(0, url.length() - 1) : url; }

    /** Pass coordinates, or a city name (blank = the default city). Never throws: failures come back as "unavailable". */
    public Weather current(String city, Double lat, Double lon) {
        try {
            WeatherMapper.Place place;
            if (lat != null && lon != null) {
                place = new WeatherMapper.Place("Your location", "", lat, lon);
            } else {
                String name = city == null || city.isBlank() ? defaultCity : city.strip();
                Map<String, Object> found = client.get()
                        .uri(geocodingUrl + "?name={name}&count=1&language=en&format=json", name)
                        .retrieve().body(JSON_MAP);
                place = WeatherMapper.parsePlace(found);
                if (place == null) return unavailable("We couldn't find \"" + name + "\". Check the spelling or try a bigger nearby city.");
            }
            String key = String.format(Locale.ROOT, "%.2f,%.2f", place.latitude(), place.longitude());
            Cached hit = cache.get(key);
            if (hit != null && hit.expiresAt().isAfter(Instant.now())) {
                Weather w = hit.value();
                return new Weather(true, null, place.name(), place.country(), w.temperature(), w.feelsLike(), w.windKmh(),
                        w.precipitationMm(), w.rainChance(), w.conditions(), w.day(), w.advice());
            }
            Map<String, Object> forecast = client.get()
                    .uri(forecastUrl + "?latitude={lat}&longitude={lon}&current=" + CURRENT
                            + "&hourly=precipitation_probability&forecast_hours=6&wind_speed_unit=kmh&timezone=auto",
                            place.latitude(), place.longitude())
                    .retrieve().body(JSON_MAP);
            WeatherMapper.Reading r = WeatherMapper.parseReading(forecast);
            if (r == null) return unavailable("The weather service returned something unexpected. Try again soon.");
            Weather result = new Weather(true, null, place.name(), place.country(), r.temperature(), r.feelsLike(), r.windKmh(),
                    r.precipitation(), r.rainChance(), WeatherMapper.conditions(r.weatherCode()), r.day(),
                    OutdoorAdvisor.advise(r.feelsLike(), r.precipitation(), r.weatherCode(), r.windKmh(), r.day(), r.rainChance()));
            if (cache.size() >= CACHE_MAX) cache.clear();
            cache.put(key, new Cached(result, Instant.now().plus(CACHE_TTL)));
            return result;
        } catch (Exception e) {
            log.warn("Open-Meteo lookup failed: {}", e.toString());
            return unavailable("Weather is unavailable right now, so we can't suggest indoor or outdoor. Try again soon.");
        }
    }

    private static Weather unavailable(String message) {
        return new Weather(false, message, "", "", 0, 0, 0, 0, 0, "", true, null);
    }
}

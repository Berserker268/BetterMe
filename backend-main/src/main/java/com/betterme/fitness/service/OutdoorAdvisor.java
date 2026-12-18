package com.betterme.fitness.service;

import java.util.ArrayList;
import java.util.List;
import static com.betterme.fitness.dto.FitnessViews.Advice;

/**
 * Turns current weather into an indoor / outdoor / either suggestion. Pure logic, easy to test.
 *
 * Indoor if ANY of: thunderstorm, snow or freezing rain, rain now (>= 0.5 mm or a rain code),
 *   rain chance >= 60% in the next hours, feels-like >= 38 or <= -5 C, wind >= 45 km/h.
 * Otherwise "either" (outdoors with care) if ANY of: rain chance 30-59%, feels-like 32-37 or -4..5 C,
 *   wind 30-44 km/h, fog, or after dark.
 * Otherwise outdoor.
 */
public final class OutdoorAdvisor {
    public static final String INDOOR = "INDOOR";
    public static final String EITHER = "EITHER";
    public static final String OUTDOOR = "OUTDOOR";

    private OutdoorAdvisor() {}

    public static Advice advise(double feelsLikeC, double precipitationMm, int weatherCode,
                                double windKmh, boolean day, int rainChancePercent) {
        List<String> against = new ArrayList<>();
        List<String> caution = new ArrayList<>();
        int feels = (int) Math.round(feelsLikeC);

        boolean raining = precipitationMm >= 0.5 || isRain(weatherCode);
        if (weatherCode >= 95 && weatherCode <= 99) against.add("Thunderstorms in the area");
        else if (isSnowOrIce(weatherCode)) against.add("Snow or freezing rain");
        else if (raining) against.add("It is raining right now");
        if (!raining && rainChancePercent >= 60) against.add("High chance of rain soon (" + rainChancePercent + "%)");
        else if (!raining && rainChancePercent >= 30) caution.add("Some chance of rain soon (" + rainChancePercent + "%)");

        if (feelsLikeC >= 38) against.add("Dangerous heat (feels like " + feels + " \u00b0C)");
        else if (feelsLikeC >= 32) caution.add("Hot (feels like " + feels + " \u00b0C): go early or late and drink water");
        else if (feelsLikeC <= -5) against.add("Very cold (feels like " + feels + " \u00b0C)");
        else if (feelsLikeC <= 5) caution.add("Cold (feels like " + feels + " \u00b0C): layer up and warm up longer");

        if (windKmh >= 45) against.add("Strong wind (" + Math.round(windKmh) + " km/h)");
        else if (windKmh >= 30) caution.add("Windy (" + Math.round(windKmh) + " km/h)");

        if (weatherCode == 45 || weatherCode == 48) caution.add("Fog: low visibility, wear bright clothing");
        if (!day) caution.add("It is dark: stick to lit routes or train indoors");

        if (!against.isEmpty()) {
            return new Advice(INDOOR, "Train indoors today", List.copyOf(against),
                    List.of("Bodyweight circuit", "Strength session", "Yoga or mobility work", "HIIT intervals (use the timer)"));
        }
        if (!caution.isEmpty()) {
            return new Advice(EITHER, "Outdoors is possible, with care", List.copyOf(caution),
                    List.of("Short run or brisk walk", "Park bodyweight workout", "Switch to a home circuit if it turns"));
        }
        return new Advice(OUTDOOR, "Great conditions to train outside",
                List.of("Comfortable " + feels + " \u00b0C, dry, and light wind"),
                List.of("Run or jog", "Cycling", "Park bodyweight workout", "Brisk walk or hike"));
    }

    static boolean isRain(int code) {
        return (code >= 51 && code <= 55) || (code >= 61 && code <= 65) || (code >= 80 && code <= 82);
    }

    static boolean isSnowOrIce(int code) {
        return code == 56 || code == 57 || code == 66 || code == 67 || (code >= 71 && code <= 77) || code == 85 || code == 86;
    }
}

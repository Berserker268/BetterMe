package com.betterme.fitness.controller;

import com.betterme.fitness.service.FitnessService;
import com.betterme.fitness.service.WeatherService;
import com.betterme.fitness.service.WgerService;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static com.betterme.fitness.dto.FitnessViews.*;

@RestController
@RequestMapping("/fitness/api")
public class FitnessApiController {
    private final FitnessService fitness;
    private final WgerService wger;
    private final WeatherService weather;

    public FitnessApiController(FitnessService fitness, WgerService wger, WeatherService weather) {
        this.fitness = fitness;
        this.wger = wger;
        this.weather = weather;
    }

    public record RoutineInput(String name, List<ItemInput> items) {}
    public record WorkoutInput(String title, String date, Integer durationSeconds, String notes,
                               List<EntryInput> entries, String tz) {}

    // ---- wger exercise library
    @GetMapping("/catalog")
    public Catalog catalog(@RequestParam(name = "category", required = false) Long category,
                           @RequestParam(name = "equipment", required = false) Long equipment,
                           @RequestParam(name = "q", required = false) String q,
                           @RequestParam(name = "page", defaultValue = "0") int page) {
        if (q != null && q.length() > 60) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Search text can be up to 60 characters.");
        return wger.catalog(category, equipment, q, page);
    }

    @GetMapping("/starters")
    public List<StarterInfo> starters() { return wger.starters(); }

    @GetMapping("/starters/{key}")
    public Draft starter(@PathVariable("key") String key) {
        if (!wger.knowsStarter(key)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown starter routine.");
        Draft draft = wger.starter(key, LocalDate.now().getDayOfYear());
        if (draft == null) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "The exercise library is unavailable right now. Try again in a minute.");
        return draft;
    }

    // ---- weather
    @GetMapping("/weather")
    public Weather weather(@RequestParam(name = "city", required = false) String city,
                           @RequestParam(name = "lat", required = false) Double lat,
                           @RequestParam(name = "lon", required = false) Double lon) {
        if ((lat == null) != (lon == null)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send both latitude and longitude.");
        if (lat != null && (lat.isNaN() || lon.isNaN() || lat < -90 || lat > 90 || lon < -180 || lon > 180))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "That location isn't valid.");
        if (city != null && city.length() > 80) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "City must be under 80 characters.");
        return weather.current(city, lat, lon);
    }

    // ---- routines
    @GetMapping("/routines")
    public List<Routine> routines(Authentication auth) { return fitness.routines(auth.getName()); }

    @PostMapping("/routines")
    public Routine createRoutine(Authentication auth, @RequestBody RoutineInput input) {
        return fitness.createRoutine(auth.getName(), input.name(), input.items());
    }

    @DeleteMapping("/routines/{id}")
    public Map<String, String> deleteRoutine(Authentication auth, @PathVariable("id") Long id) {
        fitness.deleteRoutine(auth.getName(), id);
        return Map.of("message", "Routine deleted.");
    }

    // ---- workout log
    @GetMapping("/workouts")
    public PageView<Workout> workouts(Authentication auth, @RequestParam(name = "page", defaultValue = "0") int page) {
        return fitness.history(auth.getName(), page);
    }

    @PostMapping("/workouts")
    public Workout logWorkout(Authentication auth, @RequestBody WorkoutInput in) {
        return fitness.logWorkout(auth.getName(), in.title(), in.date(), in.durationSeconds(), in.notes(), in.entries(), in.tz());
    }

    @DeleteMapping("/workouts/{id}")
    public Map<String, String> deleteWorkout(Authentication auth, @PathVariable("id") Long id) {
        fitness.deleteWorkout(auth.getName(), id);
        return Map.of("message", "Workout deleted.");
    }

    @GetMapping("/stats")
    public Summary stats(Authentication auth, @RequestParam(name = "tz", required = false) String tz) {
        return fitness.summary(auth.getName(), tz);
    }
}

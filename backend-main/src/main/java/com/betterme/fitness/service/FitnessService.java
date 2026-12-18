package com.betterme.fitness.service;

import com.betterme.fitness.model.RoutineItem;
import com.betterme.fitness.model.WorkoutEntry;
import com.betterme.fitness.repository.RoutineRepository;
import com.betterme.fitness.repository.WorkoutRepository;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import static com.betterme.fitness.dto.FitnessViews.*;

/** Personal routines and workout logs. Every read and write is for the signed-in user (found by email). */
@Service
@Transactional(readOnly = true)
public class FitnessService {
    static final int MAX_ROUTINES = 20;
    static final int MAX_ITEMS = 30;
    static final int MAX_ENTRIES = 30;
    static final int MAX_DAYS_BACK = 365;
    static final int HISTORY_PAGE = 10;

    private final UserRepository users;
    private final WorkoutRepository workouts;
    private final RoutineRepository routines;
    private final EntityManager entityManager;
    private final String defaultZone;

    public FitnessService(UserRepository users, WorkoutRepository workouts, RoutineRepository routines,
                          EntityManager entityManager,
                          @Value("${betterme.fitness.default-zone:Asia/Dhaka}") String defaultZone) {
        this.users = users;
        this.workouts = workouts;
        this.routines = routines;
        this.entityManager = entityManager;
        this.defaultZone = defaultZone;
    }

    // ---------------- routines ----------------
    public List<Routine> routines(String email) {
        User viewer = user(email);
        List<Routine> out = new ArrayList<>();
        for (com.betterme.fitness.model.Routine r : routines.findByUserIdOrderByCreatedAtDescIdDesc(viewer.getId())) out.add(routineView(r));
        return out;
    }

    @Transactional
    public Routine createRoutine(String email, String name, List<ItemInput> items) {
        User viewer = user(email);
        String clean = required(name, 80, "Give the routine a name (up to 80 characters).");
        if (items == null || items.isEmpty()) throw bad("Add at least one exercise to the routine.");
        if (items.size() > MAX_ITEMS) throw bad("A routine can have up to " + MAX_ITEMS + " exercises.");
        // Serialise this user's writes so two quick saves can't both slip past the checks below.
        entityManager.find(User.class, viewer.getId(), LockModeType.PESSIMISTIC_WRITE);
        if (routines.countByUserId(viewer.getId()) >= MAX_ROUTINES)
            throw bad("You can keep up to " + MAX_ROUTINES + " routines. Delete one first.");
        if (routines.existsByUserIdAndNameIgnoreCase(viewer.getId(), clean)) throw bad("You already have a routine with that name.");

        com.betterme.fitness.model.Routine routine = new com.betterme.fitness.model.Routine();
        routine.setUser(viewer);
        routine.setName(clean);
        int position = 0;
        for (ItemInput in : items) {
            if (in == null) throw bad("Each exercise needs a name.");
            RoutineItem item = new RoutineItem();
            item.setPosition(position++);
            item.setExerciseName(required(in.name(), 120, "Each exercise needs a name (up to 120 characters)."));
            item.setWgerId(in.wgerId());
            item.setSets(range(in.sets(), 3, 1, 20, "Sets must be between 1 and 20."));
            item.setReps(range(in.reps(), 10, 1, 500, "Reps must be between 1 and 500."));
            item.setRestSeconds(range(in.restSeconds(), 60, 0, 600, "Rest must be between 0 and 600 seconds."));
            routine.addItem(item);
        }
        return routineView(routines.save(routine));
    }

    @Transactional
    public void deleteRoutine(String email, Long id) {
        User viewer = user(email);
        com.betterme.fitness.model.Routine routine = routines.findById(id)
                .filter(r -> r.getUser().getId().equals(viewer.getId())).orElseThrow(this::missing);
        routines.delete(routine);
    }

    // ---------------- workouts ----------------
    public PageView<Workout> history(String email, int page) {
        User viewer = user(email);
        return PageView.of(workouts.findByUserIdOrderByPerformedOnDescIdDesc(viewer.getId(),
                PageRequest.of(Math.max(0, page), HISTORY_PAGE)).map(w -> workoutView(w)));
    }

    @Transactional
    public Workout logWorkout(String email, String title, String date, Integer durationSeconds, String notes,
                              List<EntryInput> entries, String tz) {
        User viewer = user(email);
        String cleanTitle = required(title, 80, "Give the workout a title (up to 80 characters).");
        LocalDate today = LocalDate.now(zone(tz));
        LocalDate day = parseDate(date, today);
        if (day.isAfter(today)) throw bad("You can't log a workout for a future date.");
        if (day.isBefore(today.minusDays(MAX_DAYS_BACK))) throw bad("That date is too far in the past.");
        if (durationSeconds == null || durationSeconds < 60) throw bad("A workout needs to be at least 1 minute long.");
        if (durationSeconds > 24 * 3600) throw bad("A workout can be at most 24 hours long.");
        String cleanNotes = notes == null || notes.isBlank() ? null : notes.strip();
        if (cleanNotes != null && cleanNotes.length() > 500) throw bad("Notes can be up to 500 characters.");
        List<EntryInput> rows = entries == null ? List.of() : entries;
        if (rows.size() > MAX_ENTRIES) throw bad("A workout can list up to " + MAX_ENTRIES + " exercises.");

        com.betterme.fitness.model.Workout workout = new com.betterme.fitness.model.Workout();
        workout.setUser(viewer);
        workout.setTitle(cleanTitle);
        workout.setPerformedOn(day);
        workout.setDurationSeconds(durationSeconds);
        workout.setNotes(cleanNotes);
        int position = 0;
        for (EntryInput in : rows) {
            if (in == null) throw bad("Each exercise needs a name.");
            WorkoutEntry entry = new WorkoutEntry();
            entry.setPosition(position++);
            entry.setExerciseName(required(in.name(), 120, "Each exercise needs a name (up to 120 characters)."));
            entry.setWgerId(in.wgerId());
            entry.setSets(range(in.sets(), 1, 1, 50, "Sets must be between 1 and 50."));
            entry.setReps(range(in.reps(), 1, 1, 500, "Reps must be between 1 and 500."));
            Double weight = in.weightKg();
            if (weight != null && (weight.isNaN() || weight.isInfinite() || weight < 0 || weight > 1000))
                throw bad("Weight must be between 0 and 1000 kg.");
            entry.setWeightKg(weight);
            workout.addEntry(entry);
        }
        return workoutView(workouts.save(workout));
    }

    @Transactional
    public void deleteWorkout(String email, Long id) {
        User viewer = user(email);
        com.betterme.fitness.model.Workout workout = workouts.findById(id)
                .filter(w -> w.getUser().getId().equals(viewer.getId())).orElseThrow(this::missing);
        workouts.delete(workout);
    }

    public Summary summary(String email, String tz) {
        User viewer = user(email);
        LocalDate today = LocalDate.now(zone(tz));
        List<FitnessStatsCalculator.Session> sessions = new ArrayList<>();
        for (com.betterme.fitness.model.Workout w : workouts.inRange(viewer.getId(),
                today.minusDays(FitnessStatsCalculator.MONTH - 1L), today)) {
            sessions.add(new FitnessStatsCalculator.Session(w.getPerformedOn(), w.getDurationSeconds()));
        }
        return FitnessStatsCalculator.summarize(today, sessions);
    }

    // ---------------- helpers ----------------
    private Routine routineView(com.betterme.fitness.model.Routine r) {
        List<DraftItem> items = new ArrayList<>();
        for (RoutineItem i : r.getItems()) {
            items.add(new DraftItem(i.getWgerId(), i.getExerciseName(), i.getSets(), i.getReps(), i.getRestSeconds()));
        }
        return new Routine(r.getId(), r.getName(), items);
    }

    private Workout workoutView(com.betterme.fitness.model.Workout w) {
        List<EntryView> entries = new ArrayList<>();
        for (WorkoutEntry e : w.getEntries()) {
            entries.add(new EntryView(e.getWgerId(), e.getExerciseName(), e.getSets(), e.getReps(), e.getWeightKg()));
        }
        return new Workout(w.getId(), w.getTitle(), w.getPerformedOn().toString(), w.getDurationSeconds(), w.getNotes(), entries);
    }

    private ZoneId zone(String tz) {
        try {
            if (tz != null && !tz.isBlank()) return ZoneId.of(tz.strip());
        } catch (DateTimeException ignored) { }
        return ZoneId.of(defaultZone);
    }

    private LocalDate parseDate(String value, LocalDate today) {
        if (value == null || value.isBlank()) return today;
        try { return LocalDate.parse(value.strip()); }
        catch (DateTimeException e) { throw bad("Use a valid date."); }
    }

    private String required(String value, int max, String message) {
        if (value == null || value.isBlank() || value.strip().length() > max) throw bad(message);
        return value.strip();
    }

    private int range(Integer value, int fallback, int min, int max, String message) {
        int v = value == null ? fallback : value;
        if (v < min || v > max) throw bad(message);
        return v;
    }

    private User user(String email) { return users.findByEmail(email).orElseThrow(this::missing); }
    private ResponseStatusException missing() { return new ResponseStatusException(HttpStatus.NOT_FOUND, "Not found or unavailable to you."); }
    private ResponseStatusException bad(String text) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, text); }
}

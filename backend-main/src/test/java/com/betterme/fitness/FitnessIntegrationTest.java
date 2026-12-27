package com.betterme.fitness;

import com.betterme.fitness.dto.FitnessViews.*;
import com.betterme.fitness.repository.RoutineRepository;
import com.betterme.fitness.repository.WorkoutRepository;
import com.betterme.fitness.service.FitnessService;
import com.betterme.fitness.service.WeatherService;
import com.betterme.fitness.service.WgerService;
import com.betterme.user.User;
import com.betterme.user.UserRepository;
import com.betterme.wisdom.DailyQuoteService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Uses a disposable in-memory database, never the team's Supabase database. wger and Open-Meteo are mocked.
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:fitness;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.driver-class-name=org.h2.Driver", "spring.datasource.username=sa",
        "spring.datasource.password=", "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.config.import=", "app.remember-me-key=fitness-test-only-key"
})
@AutoConfigureMockMvc
class FitnessIntegrationTest {
    static final String TZ = "UTC";

    @Autowired FitnessService fitness;
    @Autowired UserRepository users;
    @Autowired WorkoutRepository workouts;
    @Autowired RoutineRepository routines;
    @Autowired MockMvc mvc;
    @MockitoBean WgerService wger;
    @MockitoBean WeatherService weather;
    @MockitoBean DailyQuoteService wisdom;
    User a, b;

    @BeforeEach
    void setup() {
        workouts.deleteAll();
        routines.deleteAll();
        users.deleteAll();
        a = makeUser("Alice", "alice@test.local");
        b = makeUser("Bob", "bob@test.local");
        when(weather.defaultCity()).thenReturn("Dhaka");
    }

    User makeUser(String name, String email) {
        User user = new User();
        user.setFullName(name);
        user.setEmail(email);
        user.setPasswordHash("test-only");
        return users.save(user);
    }

    LocalDate today() { return LocalDate.now(ZoneId.of(TZ)); }
    ItemInput item(String name) { return new ItemInput(345L, name, 4, 8, 90); }
    EntryInput entry(String name) { return new EntryInput(345L, name, 3, 10, 40.5); }

    Workout log(User who, String title, LocalDate date, int minutes) {
        return fitness.logWorkout(who.getEmail(), title, date.toString(), minutes * 60, null, List.of(), TZ);
    }

    void assertRejected(Runnable action) { assertThrows(ResponseStatusException.class, action::run); }

    // ---------------- routines ----------------
    @Test
    void routinesCanBeCreatedListedAndDeleted() {
        Routine r = fitness.createRoutine(a.getEmail(), "  Push day ", List.of(item("Bench press"), item("Dips")));
        assertEquals("Push day", r.name());
        assertEquals(2, r.items().size());
        assertEquals("Bench press", r.items().get(0).name());
        assertEquals(4, r.items().get(0).sets());
        assertEquals(1, fitness.routines(a.getEmail()).size());
        fitness.deleteRoutine(a.getEmail(), r.id());
        assertEquals(0, fitness.routines(a.getEmail()).size());
    }

    @Test
    void routineInputIsValidated() {
        assertRejected(() -> fitness.createRoutine(a.getEmail(), " ", List.of(item("x"))));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "A".repeat(81), List.of(item("x"))));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "Empty", List.of()));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "Null items", null));
        List<ItemInput> tooMany = new ArrayList<>();
        for (int i = 0; i < 31; i++) tooMany.add(item("Move " + i));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "Too many", tooMany));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "Bad sets", List.of(new ItemInput(1L, "x", 0, 10, 60))));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "Bad rest", List.of(new ItemInput(1L, "x", 3, 10, 601))));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "No name", List.of(new ItemInput(1L, " ", 3, 10, 60))));
        assertEquals(0, routines.count());
    }

    @Test
    void routineDefaultsFillMissingNumbers() {
        Routine r = fitness.createRoutine(a.getEmail(), "Defaults", List.of(new ItemInput(null, "Plank", null, null, null)));
        assertEquals(3, r.items().get(0).sets());
        assertEquals(10, r.items().get(0).reps());
        assertEquals(60, r.items().get(0).restSeconds());
    }

    @Test
    void routineNamesAreUniquePerUserIgnoringCase() {
        fitness.createRoutine(a.getEmail(), "Leg day", List.of(item("Squat")));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "LEG DAY", List.of(item("Squat"))));
        fitness.createRoutine(b.getEmail(), "Leg day", List.of(item("Squat"))); // another user may reuse it
        assertEquals(2, routines.count());
    }

    @Test
    void aUserCanKeepTwentyRoutines() {
        for (int i = 0; i < 20; i++) fitness.createRoutine(a.getEmail(), "Routine " + i, List.of(item("Move")));
        assertRejected(() -> fitness.createRoutine(a.getEmail(), "One too many", List.of(item("Move"))));
        assertEquals(20, routines.count());
    }

    @Test
    void routinesArePrivate() {
        Routine mine = fitness.createRoutine(a.getEmail(), "Mine", List.of(item("Squat")));
        assertEquals(0, fitness.routines(b.getEmail()).size());
        assertRejected(() -> fitness.deleteRoutine(b.getEmail(), mine.id()));
        assertEquals(1, fitness.routines(a.getEmail()).size());
    }

    @Test
    void simultaneousSavesOfTheSameNameCreateOneRoutine() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(4);
        int created = 0;
        try {
            List<Future<Boolean>> jobs = new ArrayList<>();
            for (int i = 0; i < 4; i++) jobs.add(pool.submit(() -> {
                try {
                    fitness.createRoutine(a.getEmail(), "Same", List.of(item("Squat")));
                    return true;
                } catch (ResponseStatusException e) {
                    return false;
                }
            }));
            for (Future<Boolean> job : jobs) if (job.get()) created++;
        } finally {
            pool.shutdownNow();
        }
        assertEquals(1, created);
        assertEquals(1, routines.count());
    }

    // ---------------- workouts ----------------
    @Test
    void workoutsAreSavedWithTheirExercises() {
        Workout w = fitness.logWorkout(a.getEmail(), "Morning lift", today().toString(), 50 * 60, " felt strong ",
                List.of(entry("Squat"), new EntryInput(null, "Plank", 2, 1, null)), TZ);
        assertEquals("Morning lift", w.title());
        assertEquals(3000, w.durationSeconds());
        assertEquals("felt strong", w.notes());
        assertEquals(2, w.entries().size());
        PageView<Workout> page = fitness.history(a.getEmail(), 0);
        assertEquals(1, page.items().size());
        assertEquals("Squat", page.items().get(0).entries().get(0).name());
        assertEquals(40.5, page.items().get(0).entries().get(0).weightKg(), 0.0001);
        assertNull(page.items().get(0).entries().get(1).weightKg());
    }

    @Test
    void historyIsNewestFirstAndPagedByTen() {
        log(a, "Older", today().minusDays(3), 20);
        log(a, "Newest", today(), 20);
        assertEquals("Newest", fitness.history(a.getEmail(), 0).items().get(0).title());
        for (int i = 0; i < 10; i++) log(a, "Extra " + i, today().minusDays(1), 10);
        PageView<Workout> first = fitness.history(a.getEmail(), 0);
        assertEquals(10, first.items().size());
        assertTrue(first.hasNext());
        assertEquals(12, first.total());
        PageView<Workout> second = fitness.history(a.getEmail(), 1);
        assertEquals(2, second.items().size());
        assertFalse(second.hasNext());
    }

    @Test
    void workoutInputIsValidated() {
        assertRejected(() -> fitness.logWorkout(a.getEmail(), " ", null, 1800, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Short", null, 30, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "No duration", null, null, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Too long", null, 24 * 3600 + 1, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Future", today().plusDays(1).toString(), 1800, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Ancient", today().minusDays(400).toString(), 1800, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Bad date", "yesterday-ish", 1800, null, List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Long notes", null, 1800, "n".repeat(501), List.of(), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Neg", null, 1800, null,
                List.of(new EntryInput(null, "Squat", 3, 10, -1.0)), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "NaN", null, 1800, null,
                List.of(new EntryInput(null, "Squat", 3, 10, Double.NaN)), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Heavy", null, 1800, null,
                List.of(new EntryInput(null, "Squat", 3, 10, 1001.0)), TZ));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Bad reps", null, 1800, null,
                List.of(new EntryInput(null, "Squat", 3, 0, null)), TZ));
        List<EntryInput> tooMany = new ArrayList<>();
        for (int i = 0; i < 31; i++) tooMany.add(entry("Move " + i));
        assertRejected(() -> fitness.logWorkout(a.getEmail(), "Too many", null, 1800, null, tooMany, TZ));
        assertEquals(0, workouts.count());
    }

    @Test
    void missingDateMeansToday() {
        Workout w = fitness.logWorkout(a.getEmail(), "Walk", null, 1800, null, List.of(), TZ);
        assertEquals(today().toString(), w.date());
    }

    @Test
    void workoutsArePrivate() {
        Workout mine = log(a, "Mine", today(), 30);
        assertEquals(0, fitness.history(b.getEmail(), 0).items().size());
        assertEquals(0, fitness.summary(b.getEmail(), TZ).weekWorkouts());
        assertRejected(() -> fitness.deleteWorkout(b.getEmail(), mine.id()));
        assertEquals(1, workouts.count());
        fitness.deleteWorkout(a.getEmail(), mine.id());
        assertEquals(0, workouts.count());
    }

    @Test
    void statsAddUpMinutesAndStreak() {
        log(a, "Today", today(), 30);
        log(a, "Yesterday", today().minusDays(1), 45);
        log(a, "Last week", today().minusDays(10), 60);
        Summary s = fitness.summary(a.getEmail(), TZ);
        assertEquals(2, s.weekWorkouts());
        assertEquals(75, s.weekMinutes());
        assertEquals(3, s.monthWorkouts());
        assertEquals(135, s.monthMinutes());
        assertEquals(2, s.streak());
        assertEquals(30, s.week().get(6).minutes());
        assertTrue(s.hasAnyWorkouts());
    }

    // ---------------- web layer ----------------
    @Test
    void pagesAndApiNeedLogin() throws Exception {
        mvc.perform(get("/fitness")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/fitness/api/routines")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/fitness/api/weather")).andExpect(status().is3xxRedirection());
        mvc.perform(get("/fitness/api/catalog")).andExpect(status().is3xxRedirection());
    }

    @Test
    void pageRendersForSignedInUser() throws Exception {
        mvc.perform(get("/fitness").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(view().name("fitness"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("csrf-token")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Workout timer")));
    }

    @Test
    void routineApiNeedsCsrfAndIsPrivate() throws Exception {
        String body = "{\"name\":\"Push day\",\"items\":[{\"wgerId\":345,\"name\":\"Bench press\",\"sets\":4,\"reps\":8,\"restSeconds\":90}]}";
        mvc.perform(post("/fitness/api/routines").with(user(a.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/fitness/api/routines").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Push day"))
                .andExpect(jsonPath("$.items[0].name").value("Bench press"));
        mvc.perform(get("/fitness/api/routines").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/fitness/api/routines").with(user(b.getEmail())))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(post("/fitness/api/routines").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("You already have a routine with that name."));
    }

    @Test
    void workoutApiLogsListsAndDeletes() throws Exception {
        String body = "{\"title\":\"Run\",\"date\":\"\",\"durationSeconds\":1800,\"notes\":\"easy\",\"entries\":[],\"tz\":\"UTC\"}";
        mvc.perform(post("/fitness/api/workouts").with(user(a.getEmail()))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());
        mvc.perform(post("/fitness/api/workouts").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Run"));
        mvc.perform(get("/fitness/api/workouts").with(user(a.getEmail())))
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.total").value(1));
        mvc.perform(get("/fitness/api/stats").param("tz", TZ).with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.weekWorkouts").value(1))
                .andExpect(jsonPath("$.week.length()").value(7));
        long id = workouts.findAll().get(0).getId();
        mvc.perform(delete("/fitness/api/workouts/" + id).with(user(b.getEmail())).with(csrf()))
                .andExpect(status().isNotFound());
        mvc.perform(delete("/fitness/api/workouts/" + id).with(user(a.getEmail())).with(csrf()))
                .andExpect(status().isOk());
        assertEquals(0, workouts.count());
    }

    @Test
    void workoutApiReportsFriendlyErrors() throws Exception {
        String body = "{\"title\":\"Blink\",\"durationSeconds\":10,\"entries\":[],\"tz\":\"UTC\"}";
        mvc.perform(post("/fitness/api/workouts").with(user(a.getEmail())).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("A workout needs to be at least 1 minute long."));
    }

    @Test
    void catalogAndStartersPassThroughFromWger() throws Exception {
        Exercise squat = new Exercise(345L, "Squats", "Stand tall.", new Option(9L, "Legs"),
                List.of(new Option(7L, "none (bodyweight exercise)")), List.of("Quads"), "https://wger.de/media/s.png");
        when(wger.catalog(any(), any(), any(), anyInt())).thenReturn(
                new Catalog(true, null, List.of(new Option(9L, "Legs")), List.of(), List.of(squat), 0, false, 1));
        mvc.perform(get("/fitness/api/catalog").param("q", "squat").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(true))
                .andExpect(jsonPath("$.items[0].name").value("Squats"))
                .andExpect(jsonPath("$.items[0].category.name").value("Legs"));
        mvc.perform(get("/fitness/api/catalog").param("q", "x".repeat(61)).with(user(a.getEmail())))
                .andExpect(status().isBadRequest());

        when(wger.knowsStarter("full-body")).thenReturn(true);
        when(wger.starter(eq("full-body"), anyInt())).thenReturn(
                new Draft("Full body, no equipment", List.of(new DraftItem(345L, "Squats", 3, 12, 45))));
        mvc.perform(get("/fitness/api/starters/full-body").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].name").value("Squats"));
        mvc.perform(get("/fitness/api/starters/nope").with(user(a.getEmail())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Unknown starter routine."));
    }

    @Test
    void anUnavailableLibraryGivesAClearErrorForStarters() throws Exception {
        when(wger.knowsStarter("cardio")).thenReturn(true);
        when(wger.starter(eq("cardio"), anyInt())).thenReturn(null);
        mvc.perform(get("/fitness/api/starters/cardio").with(user(a.getEmail())))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.message").exists());
    }

    @Test
    void weatherPassesThroughAndRejectsBadCoordinates() throws Exception {
        Advice advice = new Advice("OUTDOOR", "Great conditions to train outside", List.of("Comfortable 22 \u00b0C"), List.of("Run or jog"));
        when(weather.current(any(), any(), any())).thenReturn(
                new Weather(true, null, "Dhaka", "Bangladesh", 22, 22, 8, 0, 5, "Clear sky", true, advice));
        mvc.perform(get("/fitness/api/weather").param("city", "Dhaka").with(user(a.getEmail())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.advice.verdict").value("OUTDOOR"))
                .andExpect(jsonPath("$.place").value("Dhaka"));
        mvc.perform(get("/fitness/api/weather").param("lat", "95").param("lon", "10").with(user(a.getEmail())))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/fitness/api/weather").param("lat", "10").with(user(a.getEmail())))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/fitness/api/weather").param("city", "x".repeat(81)).with(user(a.getEmail())))
                .andExpect(status().isBadRequest());
    }
}

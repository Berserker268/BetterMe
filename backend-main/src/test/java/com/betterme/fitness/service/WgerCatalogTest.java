package com.betterme.fitness.service;

import com.betterme.fitness.dto.FitnessViews.*;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class WgerCatalogTest {
    // ---- builders for wger-shaped JSON (already parsed into maps)
    private static Map<String, Object> translation(Object language, String name, String description) {
        Map<String, Object> t = new HashMap<>();
        t.put("language", language);
        t.put("name", name);
        t.put("description", description);
        return t;
    }

    private static Map<String, Object> raw(long id, long categoryId, String categoryName, List<Map<String, Object>> translations) {
        Map<String, Object> m = new HashMap<>();
        m.put("id", id);
        m.put("category", Map.of("id", categoryId, "name", categoryName));
        m.put("translations", translations);
        m.put("muscles", List.of());
        m.put("equipment", List.of());
        m.put("images", List.of());
        return m;
    }

    private static Exercise ex(long id, String name, long categoryId, String categoryName, List<Option> equipment, String image) {
        return new Exercise(id, name, "", new Option(categoryId, categoryName), equipment, List.of(), image);
    }

    private static final Option BODYWEIGHT = new Option(7L, "none (bodyweight exercise)");
    private static final Option DUMBBELL = new Option(3L, "Dumbbell");

    // ---- parsing
    @Test
    void picksTheEnglishTranslation() {
        Map<String, Object> r = raw(9, 10, "Abs", List.of(translation(1, "Kniebeuge", "de"), translation(2, "Crunches", "<p>Lie down.</p>")));
        Exercise e = WgerCatalog.parseExercise(r);
        assertNotNull(e);
        assertEquals("Crunches", e.name());
        assertEquals(9L, e.id());
        assertEquals("Abs", e.category().name());
    }

    @Test
    void acceptsOtherWaysOfNamingEnglish() {
        assertNotNull(WgerCatalog.parseExercise(raw(1, 1, "Legs", List.of(translation("en", "Squat", "")))));
        assertNotNull(WgerCatalog.parseExercise(raw(2, 1, "Legs", List.of(translation(Map.of("short_name", "en"), "Lunge", "")))));
        assertNotNull(WgerCatalog.parseExercise(raw(3, 1, "Legs", List.of(translation(Map.of("id", 2), "Step up", "")))));
    }

    @Test
    void skipsExercisesWithoutAnEnglishNameOrId() {
        assertNull(WgerCatalog.parseExercise(raw(1, 1, "Legs", List.of(translation(1, "Kniebeuge", "")))));
        assertNull(WgerCatalog.parseExercise(raw(1, 1, "Legs", List.of(translation(2, "   ", "")))));
        assertNull(WgerCatalog.parseExercise(raw(1, 1, "Legs", List.of())));
        assertNull(WgerCatalog.parseExercise(new HashMap<>()));
        assertNull(WgerCatalog.parseExercise(null));
    }

    @Test
    void turnsHtmlDescriptionsIntoPlainText() {
        assertEquals("Stand tall. Bend & go",
                WgerCatalog.stripHtml("<p>Stand <b>tall</b>.</p><ul><li>Bend</li></ul>&amp; go"));
        assertEquals("", WgerCatalog.stripHtml(null));
        String longText = "a".repeat(600);
        String cut = WgerCatalog.stripHtml(longText);
        assertEquals(500, cut.length());
        assertTrue(cut.endsWith("\u2026"));
    }

    @Test
    void readsMusclesEquipmentAndTheMainHttpsImage() {
        Map<String, Object> r = raw(5, 11, "Chest", List.of(translation(2, "Push-up", "")));
        r.put("muscles", List.of(Map.of("name", "Pectoralis major", "name_en", "Chest"), Map.of("name", "Serratus anterior", "name_en", "")));
        r.put("equipment", List.of(Map.of("id", 7, "name", "none (bodyweight exercise)")));
        r.put("images", List.of(
                Map.of("image", "http://insecure.example/a.png", "is_main", true),
                Map.of("image", "https://wger.de/media/a.png", "is_main", false),
                Map.of("image", "https://wger.de/media/main.png", "is_main", true)));
        Exercise e = WgerCatalog.parseExercise(r);
        assertEquals(List.of("Chest", "Serratus anterior"), e.muscles());
        assertEquals(1, e.equipment().size());
        assertEquals("https://wger.de/media/main.png", e.imageUrl());
    }

    @Test
    void ignoresImagesThatAreNotHttps() {
        Map<String, Object> r = raw(5, 11, "Chest", List.of(translation(2, "Push-up", "")));
        r.put("images", List.of(Map.of("image", "http://insecure.example/a.png", "is_main", true)));
        assertNull(WgerCatalog.parseExercise(r).imageUrl());
    }

    // ---- browsing
    private static List<Exercise> library(int n) {
        List<Exercise> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            boolean even = i % 2 == 0;
            list.add(ex(i, String.format("Ex %02d", i), even ? 9 : 10, even ? "Legs" : "Abs",
                    even ? List.of(DUMBBELL) : List.of(BODYWEIGHT), null));
        }
        return list;
    }

    @Test
    void pagesAreTwelveLongAndSorted() {
        List<Exercise> all = library(30);
        Catalog first = WgerCatalog.query(all, null, null, null, 0);
        assertTrue(first.available());
        assertEquals(12, first.items().size());
        assertEquals("Ex 00", first.items().get(0).name());
        assertTrue(first.hasNext());
        assertEquals(30, first.total());
        Catalog last = WgerCatalog.query(all, null, null, null, 2);
        assertEquals(6, last.items().size());
        assertFalse(last.hasNext());
        assertEquals(0, WgerCatalog.query(all, null, null, null, 9).items().size());
        assertEquals(0, WgerCatalog.query(all, null, null, null, -3).page());
    }

    @Test
    void filtersByCategoryEquipmentAndText() {
        List<Exercise> all = library(30);
        assertEquals(15, WgerCatalog.query(all, 9L, null, null, 0).total());
        assertEquals(15, WgerCatalog.query(all, null, 7L, null, 0).total());
        assertEquals(0, WgerCatalog.query(all, 9L, 7L, null, 0).total()); // Legs items all use dumbbells
        assertEquals(1, WgerCatalog.query(all, null, null, "ex 07", 0).total());
        assertEquals(1, WgerCatalog.query(all, null, null, "  EX 07 ", 0).total());
        assertEquals(0, WgerCatalog.query(all, null, null, "nothing like this", 0).total());
    }

    @Test
    void offersEachCategoryAndEquipmentOnce() {
        Catalog c = WgerCatalog.query(library(30), null, null, null, 0);
        assertEquals(2, c.categories().size());
        assertEquals("Abs", c.categories().get(0).name());
        assertEquals(2, c.equipment().size());
        assertEquals("Dumbbell", c.equipment().get(0).name());
    }

    // ---- starter routines
    private static List<Exercise> gym() {
        List<Exercise> list = new ArrayList<>();
        long id = 100;
        for (String cat : new String[]{"Legs", "Chest", "Abs", "Shoulders", "Back", "Arms", "Calves", "Cardio"}) {
            for (int i = 0; i < 6; i++) {
                boolean bodyweight = i % 2 == 0;
                list.add(ex(id++, cat + " move " + i, 1, cat, bodyweight ? List.of(BODYWEIGHT) : List.of(DUMBBELL), i == 0 ? "https://wger.de/x.png" : null));
            }
        }
        return list;
    }

    @Test
    void listsTheStarterTemplates() {
        List<StarterInfo> starters = WgerCatalog.starters();
        assertEquals(4, starters.size());
        assertNotNull(WgerCatalog.template("full-body"));
        assertNull(WgerCatalog.template("nope"));
    }

    @Test
    void bodyweightStarterOnlyUsesBodyweightExercises() {
        Draft d = WgerCatalog.buildStarter(gym(), WgerCatalog.template("full-body"), 3);
        assertEquals(6, d.items().size()); // legs 2 + chest 1 + abs 2 + shoulders 1
        Set<Long> equipmentFree = new HashSet<>();
        for (Exercise e : gym()) if (WgerCatalog.isBodyweight(e)) equipmentFree.add(e.id());
        for (DraftItem i : d.items()) assertTrue(equipmentFree.contains(i.wgerId()));
    }

    @Test
    void startersHaveNoDuplicatesAndUseSensibleNumbers() {
        Draft d = WgerCatalog.buildStarter(gym(), WgerCatalog.template("upper-body"), 0);
        assertEquals(7, d.items().size()); // chest 2 + back 2 + shoulders 1 + arms 2
        Set<Long> ids = new HashSet<>();
        for (DraftItem i : d.items()) {
            assertTrue(ids.add(i.wgerId()));
            assertTrue(i.sets() >= 1 && i.reps() >= 1 && i.restSeconds() >= 0);
        }
    }

    @Test
    void theSeedRotatesTheChoice() {
        Draft a = WgerCatalog.buildStarter(gym(), WgerCatalog.template("lower-core"), 0);
        Draft b = WgerCatalog.buildStarter(gym(), WgerCatalog.template("lower-core"), 1);
        assertNotEquals(a.items().get(0).wgerId(), b.items().get(0).wgerId());
        assertEquals(a, WgerCatalog.buildStarter(gym(), WgerCatalog.template("lower-core"), 0)); // same seed, same result
    }

    @Test
    void missingCategoriesAreSkippedNotInvented() {
        List<Exercise> noShoulders = new ArrayList<>();
        for (Exercise e : gym()) if (!e.category().name().equals("Shoulders")) noShoulders.add(e);
        assertEquals(5, WgerCatalog.buildStarter(noShoulders, WgerCatalog.template("full-body"), 0).items().size());
        assertEquals(0, WgerCatalog.buildStarter(List.of(), WgerCatalog.template("cardio"), 0).items().size());
    }
}

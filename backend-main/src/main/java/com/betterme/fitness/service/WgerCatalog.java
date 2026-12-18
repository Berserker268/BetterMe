package com.betterme.fitness.service;

import java.util.*;
import java.util.regex.Pattern;
import static com.betterme.fitness.dto.FitnessViews.*;

/** Pure logic for the wger exercise library: parsing, filtering, paging and starter routines. */
public final class WgerCatalog {
    public static final int PAGE_SIZE = 12;
    private static final int MAX_DESCRIPTION = 500;
    private static final Pattern BREAKS = Pattern.compile("(?i)<br\\s*/?>|</p>|</li>");
    private static final Pattern TAGS = Pattern.compile("<[^>]*>");

    public record Slot(String category, int count, int sets, int reps, int restSeconds) {}
    public record Template(String key, String name, String description, boolean bodyweightOnly, List<Slot> slots) {}

    public static final List<Template> TEMPLATES = List.of(
            new Template("full-body", "Full body, no equipment",
                    "Legs, chest, core and shoulders using only your bodyweight.", true,
                    List.of(new Slot("Legs", 2, 3, 12, 45), new Slot("Chest", 1, 3, 12, 45),
                            new Slot("Abs", 2, 3, 15, 30), new Slot("Shoulders", 1, 3, 10, 45))),
            new Template("upper-body", "Upper body strength", "Chest, back, shoulders and arms.", false,
                    List.of(new Slot("Chest", 2, 4, 8, 90), new Slot("Back", 2, 4, 8, 90),
                            new Slot("Shoulders", 1, 3, 10, 60), new Slot("Arms", 2, 3, 12, 60))),
            new Template("lower-core", "Lower body and core", "Legs, calves and abs.", false,
                    List.of(new Slot("Legs", 3, 4, 10, 90), new Slot("Calves", 1, 3, 15, 45), new Slot("Abs", 2, 3, 15, 45))),
            new Template("cardio", "Cardio burn", "Cardio exercises in short rounds. Pair it with the interval timer.", false,
                    List.of(new Slot("Cardio", 4, 3, 20, 30))));

    private WgerCatalog() {}

    // ---------- parsing ----------
    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object o) { return o instanceof Map<?, ?> m ? (Map<String, Object>) m : null; }

    private static List<Map<String, Object>> maps(Object o) {
        List<Map<String, Object>> out = new ArrayList<>();
        if (o instanceof List<?> list) for (Object item : list) { Map<String, Object> m = map(item); if (m != null) out.add(m); }
        return out;
    }

    static boolean isEnglish(Object language) {
        if (language instanceof Number n) return n.intValue() == 2;
        if (language instanceof String s) return s.equalsIgnoreCase("en") || s.equals("2");
        Map<String, Object> m = map(language);
        if (m != null) return isEnglish(m.get("short_name")) || (m.get("id") instanceof Number n && n.intValue() == 2);
        return false;
    }

    public static String stripHtml(String html) {
        if (html == null) return "";
        String text = TAGS.matcher(BREAKS.matcher(html).replaceAll(" ")).replaceAll("");
        text = text.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'").replaceAll("\\s+", " ").trim();
        return text.length() > MAX_DESCRIPTION ? text.substring(0, MAX_DESCRIPTION - 1).trim() + "\u2026" : text;
    }

    /** One wger "exerciseinfo" object -> Exercise, or null when it has no English name. */
    public static Exercise parseExercise(Map<String, Object> raw) {
        if (raw == null || !(raw.get("id") instanceof Number id)) return null;
        Map<String, Object> translation = null;
        for (Map<String, Object> t : maps(raw.get("translations"))) {
            if (isEnglish(t.get("language"))) { translation = t; break; }
        }
        if (translation == null) return null;
        Object nameValue = translation.get("name");
        if (!(nameValue instanceof String) || ((String) nameValue).isBlank()) return null;
        String name = ((String) nameValue).trim();
        if (name.length() > 120) name = name.substring(0, 120);

        Option category = null;
        Map<String, Object> cat = map(raw.get("category"));
        if (cat != null && cat.get("id") instanceof Number cid && cat.get("name") instanceof String cname) {
            category = new Option(cid.longValue(), cname);
        }
        List<Option> equipment = new ArrayList<>();
        for (Map<String, Object> e : maps(raw.get("equipment"))) {
            if (e.get("id") instanceof Number eid && e.get("name") instanceof String ename) equipment.add(new Option(eid.longValue(), ename));
        }
        List<String> muscles = new ArrayList<>();
        for (Map<String, Object> m : maps(raw.get("muscles"))) {
            Object en = m.get("name_en");
            Object plain = m.get("name");
            String label = en instanceof String s && !s.isBlank() ? s : plain instanceof String p ? p : null;
            if (label != null && !muscles.contains(label)) muscles.add(label);
        }
        String image = null;
        for (Map<String, Object> img : maps(raw.get("images"))) {
            if (img.get("image") instanceof String url && url.startsWith("https://")) {
                if (image == null || Boolean.TRUE.equals(img.get("is_main"))) image = url;
                if (Boolean.TRUE.equals(img.get("is_main"))) break;
            }
        }
        return new Exercise(id.longValue(), name, stripHtml(translation.get("description") instanceof String d ? d : ""),
                category, List.copyOf(equipment), List.copyOf(muscles), image);
    }

    // ---------- browse ----------
    public static Catalog query(List<Exercise> all, Long categoryId, Long equipmentId, String q, int page) {
        String needle = q == null ? "" : q.strip().toLowerCase(Locale.ROOT);
        List<Exercise> filtered = new ArrayList<>();
        for (Exercise e : all) {
            if (categoryId != null && (e.category() == null || !categoryId.equals(e.category().id()))) continue;
            if (equipmentId != null && e.equipment().stream().noneMatch(o -> equipmentId.equals(o.id()))) continue;
            if (!needle.isEmpty() && !e.name().toLowerCase(Locale.ROOT).contains(needle)) continue;
            filtered.add(e);
        }
        filtered.sort(Comparator.comparing(Exercise::name, String.CASE_INSENSITIVE_ORDER));
        int from = Math.max(0, page) * PAGE_SIZE;
        int to = Math.min(filtered.size(), from + PAGE_SIZE);
        List<Exercise> slice = from >= filtered.size() ? List.of() : List.copyOf(filtered.subList(from, to));
        return new Catalog(true, null, categories(all), equipment(all), slice, Math.max(0, page), to < filtered.size(), filtered.size());
    }

    static List<Option> categories(List<Exercise> all) {
        Map<Long, Option> found = new TreeMap<>();
        for (Exercise e : all) if (e.category() != null) found.putIfAbsent(e.category().id(), e.category());
        return sorted(found.values());
    }

    static List<Option> equipment(List<Exercise> all) {
        Map<Long, Option> found = new TreeMap<>();
        for (Exercise e : all) for (Option o : e.equipment()) found.putIfAbsent(o.id(), o);
        return sorted(found.values());
    }

    private static List<Option> sorted(Collection<Option> options) {
        List<Option> list = new ArrayList<>(options);
        list.sort(Comparator.comparing(Option::name, String.CASE_INSENSITIVE_ORDER));
        return List.copyOf(list);
    }

    // ---------- starter routines ----------
    public static List<StarterInfo> starters() {
        List<StarterInfo> out = new ArrayList<>();
        for (Template t : TEMPLATES) out.add(new StarterInfo(t.key(), t.name(), t.description()));
        return out;
    }

    public static Template template(String key) {
        for (Template t : TEMPLATES) if (t.key().equals(key)) return t;
        return null;
    }

    /** Picks exercises for each slot. The seed rotates the choice (e.g. by day of year) so it isn't always the same. */
    public static Draft buildStarter(List<Exercise> all, Template template, int seed) {
        List<DraftItem> items = new ArrayList<>();
        Set<Long> used = new HashSet<>();
        int slotIndex = 0;
        for (Slot slot : template.slots()) {
            List<Exercise> candidates = new ArrayList<>();
            for (Exercise e : all) {
                if (e.category() == null || !e.category().name().equalsIgnoreCase(slot.category())) continue;
                if (template.bodyweightOnly() && !isBodyweight(e)) continue;
                candidates.add(e);
            }
            candidates.sort(Comparator.comparing((Exercise e) -> e.imageUrl() == null)
                    .thenComparing(Exercise::name, String.CASE_INSENSITIVE_ORDER));
            int n = candidates.size();
            if (n > 0) {
                int start = Math.floorMod(seed * 7 + slotIndex * 3, n);
                int taken = 0;
                for (int i = 0; i < n && taken < slot.count(); i++) {
                    Exercise e = candidates.get((start + i) % n);
                    if (used.add(e.id())) {
                        items.add(new DraftItem(e.id(), e.name(), slot.sets(), slot.reps(), slot.restSeconds()));
                        taken++;
                    }
                }
            }
            slotIndex++;
        }
        return new Draft(template.name(), List.copyOf(items));
    }

    static boolean isBodyweight(Exercise e) {
        if (e.equipment().isEmpty()) return true;
        return e.equipment().stream().allMatch(o -> o.name().toLowerCase(Locale.ROOT).contains("bodyweight")
                || o.name().toLowerCase(Locale.ROOT).startsWith("none"));
    }
}

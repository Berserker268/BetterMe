package com.betterme.pet.model;

import java.util.List;

public enum PetStage {
    EGG(0, "Ember Egg", "Warm and waiting to hatch.", 0),
    HATCHLING(1, "Spark Sprout", "Freshly awakened by your first steps.", 50),
    COMPANION(2, "Kindled Kit", "Growing steady alongside your habits.", 200),
    GUARDIAN(3, "Lantern Fox", "Bright, focused, and proud of your consistency.", 500),
    ASCENDANT(4, "Dawn Phoenix", "Radiant proof of sustained effort.", 1000);

    private final int order;
    private final String title;
    private final String tagline;
    private final int minXp;

    PetStage(int order, String title, String tagline, int minXp) {
        this.order = order;
        this.title = title;
        this.tagline = tagline;
        this.minXp = minXp;
    }

    public int getOrder() {
        return order;
    }

    public String getTitle() {
        return title;
    }

    public String getTagline() {
        return tagline;
    }

    public int getMinXp() {
        return minXp;
    }

    public PetStage next() {
        PetStage[] values = values();
        return order + 1 < values.length ? values[order + 1] : null;
    }

    public static PetStage forXp(int totalXp) {
        int safeXp = Math.max(0, totalXp);
        PetStage matched = EGG;
        for (PetStage stage : values()) {
            if (safeXp >= stage.minXp) {
                matched = stage;
            }
        }
        return matched;
    }

    public static PetStage max(PetStage a, PetStage b) {
        if (a == null) return b == null ? EGG : b;
        if (b == null) return a;
        return a.order >= b.order ? a : b;
    }

    public static List<PetStage> ordered() {
        return List.of(values());
    }
}

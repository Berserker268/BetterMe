package com.betterme.profile.dto;

import java.time.LocalDate;
import java.util.List;

public final class ProfileViews {
    private ProfileViews() {}
    public record Shell(String name, String initials, String photoUrl) {}
    public record Details(String name, String bio, String initials) {}
    public record Goal(Long id, String title, int progress, String status, LocalDate deadline) {}
    public record Friend(String name, String initials, String photoUrl) {}
    public record Day(String label, String date, boolean active, boolean today) {}
    public record PetCard(String name, String stage, String stageTitle, int health, String moodLabel, int progressPercent) {}
    public record Page(String name, String bio, String initials, String photoUrl, long totalGoals,
                       long completedGoals, long journalEntries, long friendsCount, int streak,
                       int activeDays, int consistency, int reflectionDays, int prayerDays,
                       String characterTitle, String characterSummary, List<Goal> goals,
                       List<Friend> friends, List<Day> week, PetCard pet) {}
}

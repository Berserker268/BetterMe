package com.betterme.notification.model;

import java.util.List;

public final class NotificationType {

    public static final String GOAL = "GOAL";
    public static final String STREAK = "STREAK";
    public static final String CHALLENGE = "CHALLENGE";
    public static final String FRIEND = "FRIEND";
    public static final String BOOKING = "BOOKING";
    public static final String SYSTEM = "SYSTEM";

    public static final List<String> ALL = List.of(
            GOAL, STREAK, CHALLENGE, FRIEND, BOOKING, SYSTEM
    );

    private NotificationType() {
    }

    public static String normalize(String type) {
        if (type == null || type.isBlank()) {
            return SYSTEM;
        }
        return type.trim().toUpperCase();
    }

    public static String label(String type) {
        return switch (normalize(type)) {
            case GOAL -> "Goals & Milestones";
            case STREAK -> "Streak Warnings";
            case CHALLENGE -> "Group Challenges";
            case FRIEND -> "Friends & Social";
            case BOOKING -> "Mentor Bookings";
            default -> "System Announcements";
        };
    }

    public static String description(String type) {
        return switch (normalize(type)) {
            case GOAL -> "Goal completions, milestones, and upcoming deadlines.";
            case STREAK -> "Warnings when a daily streak is about to break.";
            case CHALLENGE -> "Challenge invites, daily reminders, leaderboard changes, and earned badges.";
            case FRIEND -> "Friend requests, likes, and comments from your circle.";
            case BOOKING -> "Mentor booking confirmations and session reminders.";
            default -> "Important BetterMe account and platform alerts.";
        };
    }
}

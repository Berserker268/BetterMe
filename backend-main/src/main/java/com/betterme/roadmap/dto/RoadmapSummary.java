package com.betterme.roadmap.dto;

import java.time.LocalDateTime;

public class RoadmapSummary {

    private final Long id;
    private final String title;
    private final String goalTitle;
    private final int totalSteps;
    private final int completedSteps;
    private final int completionPercent;
    private final LocalDateTime createdAt;

    public RoadmapSummary(Long id, String title, String goalTitle,
                          int totalSteps, int completedSteps,
                          int completionPercent, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.goalTitle = goalTitle;
        this.totalSteps = totalSteps;
        this.completedSteps = completedSteps;
        this.completionPercent = completionPercent;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getGoalTitle() {
        return goalTitle;
    }

    public int getTotalSteps() {
        return totalSteps;
    }

    public int getCompletedSteps() {
        return completedSteps;
    }

    public int getCompletionPercent() {
        return completionPercent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
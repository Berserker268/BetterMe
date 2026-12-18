package com.betterme.roadmap.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.betterme.roadmap.model.RoadmapStep;

public class RoadmapDetail {

    private final Long id;
    private final String title;
    private final String goalTitle;
    private final int totalSteps;
    private final int completedSteps;
    private final int completionPercent;
    private final LocalDateTime createdAt;
    private final List<RoadmapStep> steps;

    public RoadmapDetail(Long id, String title, String goalTitle,
                         int totalSteps, int completedSteps, int completionPercent,
                         LocalDateTime createdAt, List<RoadmapStep> steps) {
        this.id = id;
        this.title = title;
        this.goalTitle = goalTitle;
        this.totalSteps = totalSteps;
        this.completedSteps = completedSteps;
        this.completionPercent = completionPercent;
        this.createdAt = createdAt;
        this.steps = steps;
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

    public List<RoadmapStep> getSteps() {
        return steps;
    }
}
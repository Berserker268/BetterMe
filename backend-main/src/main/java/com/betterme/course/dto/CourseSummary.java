package com.betterme.course.dto;

import java.time.LocalDateTime;

public class CourseSummary {

    private final Long id;
    private final String title;
    private final String description;
    private final int moduleCount;
    private final int totalLessons;
    private final int completedLessons;
    private final int completionPercent;
    private final LocalDateTime createdAt;

    public CourseSummary(Long id, String title, String description,
                         int moduleCount, int totalLessons, int completedLessons,
                         int completionPercent, LocalDateTime createdAt) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.moduleCount = moduleCount;
        this.totalLessons = totalLessons;
        this.completedLessons = completedLessons;
        this.completionPercent = completionPercent;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public int getModuleCount() {
        return moduleCount;
    }

    public int getTotalLessons() {
        return totalLessons;
    }

    public int getCompletedLessons() {
        return completedLessons;
    }

    public int getCompletionPercent() {
        return completionPercent;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
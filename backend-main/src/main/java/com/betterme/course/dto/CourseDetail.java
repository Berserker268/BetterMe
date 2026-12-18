package com.betterme.course.dto;

import java.time.LocalDateTime;
import java.util.List;

public class CourseDetail {

    private final Long id;
    private final String title;
    private final String description;
    private final int totalLessons;
    private final int completedLessons;
    private final int completionPercent;
    private final LocalDateTime createdAt;
    private final List<CourseModuleView> modules;

    public CourseDetail(Long id, String title, String description,
                        int totalLessons, int completedLessons, int completionPercent,
                        LocalDateTime createdAt, List<CourseModuleView> modules) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.totalLessons = totalLessons;
        this.completedLessons = completedLessons;
        this.completionPercent = completionPercent;
        this.createdAt = createdAt;
        this.modules = modules;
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

    public List<CourseModuleView> getModules() {
        return modules;
    }
}
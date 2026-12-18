package com.betterme.course.dto;

import java.util.List;

import com.betterme.course.model.Lesson;

public class CourseModuleView {

    private final Long id;
    private final int moduleOrder;
    private final String title;
    private final int totalLessons;
    private final int completedLessons;
    private final int completionPercent;
    private final List<Lesson> lessons;

    public CourseModuleView(Long id, int moduleOrder, String title,
                            int totalLessons, int completedLessons,
                            int completionPercent, List<Lesson> lessons) {
        this.id = id;
        this.moduleOrder = moduleOrder;
        this.title = title;
        this.totalLessons = totalLessons;
        this.completedLessons = completedLessons;
        this.completionPercent = completionPercent;
        this.lessons = lessons;
    }

    public Long getId() {
        return id;
    }

    public int getModuleOrder() {
        return moduleOrder;
    }

    public String getTitle() {
        return title;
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

    public List<Lesson> getLessons() {
        return lessons;
    }
}
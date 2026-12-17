package com.betterme.roadmap.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RoadmapForm {

    @NotBlank(message = "Roadmap title is required")
    @Size(max = 150, message = "Title cannot exceed 150 characters")
    private String title;

    private Long goalId;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public Long getGoalId() {
        return goalId;
    }

    public void setGoalId(Long goalId) {
        this.goalId = goalId;
    }
}
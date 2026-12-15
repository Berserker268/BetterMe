package com.betterme.roadmap.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class RoadmapStepForm {

    @NotBlank(message = "Step title is required")
    @Size(max = 150, message = "Step title cannot exceed 150 characters")
    private String title;

    @Size(max = 500, message = "Resource link cannot exceed 500 characters")
    private String resourceUrl;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getResourceUrl() {
        return resourceUrl;
    }

    public void setResourceUrl(String resourceUrl) {
        this.resourceUrl = resourceUrl;
    }
}
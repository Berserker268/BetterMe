package com.betterme.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class LessonForm {

    @NotBlank(message = "Lesson title is required")
    @Size(max = 150, message = "Lesson title cannot exceed 150 characters")
    private String title;

    @Size(max = 500, message = "Content link cannot exceed 500 characters")
    private String contentUrl;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getContentUrl() {
        return contentUrl;
    }

    public void setContentUrl(String contentUrl) {
        this.contentUrl = contentUrl;
    }
}
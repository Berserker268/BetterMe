package com.betterme.course.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CourseModuleForm {

    @NotBlank(message = "Module title is required")
    @Size(max = 150, message = "Module title cannot exceed 150 characters")
    private String title;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }
}
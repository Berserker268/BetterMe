package com.betterme.pet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public class PetRenameRequest {

    @NotBlank(message = "Please enter a name for your companion.")
    @Size(min = 1, max = 30, message = "Companion name must be between 1 and 30 characters.")
    @Pattern(
            regexp = "^[\\p{L}\\p{N}][\\p{L}\\p{N} '\\-._]*$",
            message = "Use letters, numbers, spaces, hyphens, apostrophes, periods, or underscores."
    )
    private String name;

    public PetRenameRequest() {
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name == null ? null : name.trim().replaceAll("\\s+", " ");
    }
}

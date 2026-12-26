package com.betterme.pet.dto;

import jakarta.validation.constraints.NotBlank;

public class PetInteractRequest {

    @NotBlank(message = "Please choose an interaction.")
    private String type;

    public PetInteractRequest() {
    }

    public String getType() {
        return type;
    }

    public void setType(String type) {
        this.type = type == null ? null : type.trim();
    }
}

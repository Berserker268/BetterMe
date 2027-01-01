package com.betterme.coach.dto;

import com.betterme.coach.model.CoachPersona;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public class CoachChatRequest {

    @NotNull(message = "Please choose a coach persona.")
    private CoachPersona persona;

    @NotBlank(message = "Please enter a message for your coach.")
    @Size(max = 1000, message = "Message must be 1000 characters or fewer.")
    private String message;

    public CoachPersona getPersona() {
        return persona;
    }

    public void setPersona(CoachPersona persona) {
        this.persona = persona;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }
}
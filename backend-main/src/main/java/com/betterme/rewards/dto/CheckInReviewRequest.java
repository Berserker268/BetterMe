package com.betterme.rewards.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public class CheckInReviewRequest {

    @NotBlank(message = "Please choose CONFIRM or QUESTION.")
    private String action;

    @Size(max = 200, message = "Keep your note under 200 characters.")
    private String note;

    public CheckInReviewRequest() {
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action == null ? null : action.trim();
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note == null ? null : note.trim();
    }
}

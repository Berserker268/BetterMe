
package com.betterme.rewards.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public class PartnershipRequest {

    @NotBlank(message = "Please enter your partner's email.")
    @Email(message = "Please enter a valid email address.")
    private String recipientEmail;

    public PartnershipRequest() {
    }

    public String getRecipientEmail() {
        return recipientEmail;
    }

    public void setRecipientEmail(String recipientEmail) {
        this.recipientEmail = recipientEmail == null ? null : recipientEmail.trim();
    }
}

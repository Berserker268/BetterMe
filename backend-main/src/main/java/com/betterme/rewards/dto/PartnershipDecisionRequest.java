
package com.betterme.rewards.dto;

import jakarta.validation.constraints.NotNull;

public class PartnershipDecisionRequest {

    @NotNull(message = "Decision is required.")
    private Boolean accept;

    public PartnershipDecisionRequest() {
    }

    public Boolean getAccept() {
        return accept;
    }

    public void setAccept(Boolean accept) {
        this.accept = accept;
    }
}

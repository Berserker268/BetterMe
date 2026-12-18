
package com.betterme.rewards.dto;

import java.time.LocalDateTime;

public class PartnershipResponse {

    private Long id;
    private String requesterName;
    private String requesterEmail;
    private LocalDateTime createdAt;

    public PartnershipResponse(
            Long id,
            String requesterName,
            String requesterEmail,
            LocalDateTime createdAt) {

        this.id = id;
        this.requesterName = requesterName;
        this.requesterEmail = requesterEmail;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getRequesterName() {
        return requesterName;
    }

    public String getRequesterEmail() {
        return requesterEmail;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

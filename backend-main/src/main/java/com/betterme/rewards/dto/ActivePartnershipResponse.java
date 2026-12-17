
package com.betterme.rewards.dto;

import java.time.LocalDateTime;

public class ActivePartnershipResponse {

    private Long partnershipId;
    private String partnerName;
    private String partnerEmail;
    private LocalDateTime since;

    public ActivePartnershipResponse(
            Long partnershipId,
            String partnerName,
            String partnerEmail,
            LocalDateTime since) {

        this.partnershipId = partnershipId;
        this.partnerName = partnerName;
        this.partnerEmail = partnerEmail;
        this.since = since;
    }

    public Long getPartnershipId() {
        return partnershipId;
    }

    public String getPartnerName() {
        return partnerName;
    }

    public String getPartnerEmail() {
        return partnerEmail;
    }

    public LocalDateTime getSince() {
        return since;
    }
}

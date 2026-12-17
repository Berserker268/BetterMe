
package com.betterme.rewards.dto;

import java.time.LocalDateTime;

public class XpTransactionResponse {

    private String activityType;
    private Integer xpAmount;
    private LocalDateTime createdAt;

    public XpTransactionResponse(
            String activityType,
            Integer xpAmount,
            LocalDateTime createdAt) {

        this.activityType = activityType;
        this.xpAmount = xpAmount;
        this.createdAt = createdAt;
    }

    public String getActivityType() {
        return activityType;
    }

    public Integer getXpAmount() {
        return xpAmount;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}

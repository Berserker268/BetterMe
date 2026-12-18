
package com.betterme.rewards.dto;

import java.time.LocalDateTime;

public class BadgeResponse {

    private String name;
    private String description;
    private String icon;
    private LocalDateTime unlockedAt;

    public BadgeResponse(
            String name,
            String description,
            String icon,
            LocalDateTime unlockedAt) {

        this.name = name;
        this.description = description;
        this.icon = icon;
        this.unlockedAt = unlockedAt;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getIcon() {
        return icon;
    }

    public LocalDateTime getUnlockedAt() {
        return unlockedAt;
    }
}

package com.betterme.rewards.dto;
import java.time.LocalDateTime;
public record BadgeView(String name, String description, String icon, boolean earned,
                        int current, int target, String unit, LocalDateTime unlockedAt) {}

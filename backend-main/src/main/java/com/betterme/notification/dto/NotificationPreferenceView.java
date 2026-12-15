package com.betterme.notification.dto;

public class NotificationPreferenceView {

    private final String type;
    private final String label;
    private final String description;
    private final boolean inAppEnabled;
    private final boolean emailEnabled;

    public NotificationPreferenceView(String type,
                                      String label,
                                      String description,
                                      boolean inAppEnabled,
                                      boolean emailEnabled) {
        this.type = type;
        this.label = label;
        this.description = description;
        this.inAppEnabled = inAppEnabled;
        this.emailEnabled = emailEnabled;
    }

    public String getType() {
        return type;
    }

    public String getLabel() {
        return label;
    }

    public String getDescription() {
        return description;
    }

    public boolean isInAppEnabled() {
        return inAppEnabled;
    }

    public boolean isEmailEnabled() {
        return emailEnabled;
    }
}
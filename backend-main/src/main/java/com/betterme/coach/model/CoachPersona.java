package com.betterme.coach.model;

import java.util.List;

public enum CoachPersona {
    TRAINER(
            "Trainer",
            "Energetic & Direct",
            "Pushes consistency, daily discipline, and immediate momentum.",
            "bi-lightning-charge-fill",
            "persona-trainer",
            List.of(
                    "I keep putting off my workout and habits today.",
                    "Give me a 10-minute reset to get back on track.",
                    "How do I protect my streak when I feel tired?"
            )
    ),
    ADVISOR(
            "Advisor",
            "Calm & Structured",
            "Breaks overwhelming goals into clear, realistic study and project plans.",
            "bi-compass-fill",
            "persona-advisor",
            List.of(
                    "Help me plan the next 2 hours around my top goal.",
                    "I have too many deadlines—what should I tackle first?",
                    "Break my lowest-progress goal into a simple next step."
            )
    ),
    MONK(
            "Monk Mentor",
            "Mindful & Reflective",
            "Brings clarity, patience, and calm focus when your head feels noisy.",
            "bi-brightness-alt-high-fill",
            "persona-monk",
            List.of(
                    "I feel overwhelmed and scattered today.",
                    "Help me slow down without losing my momentum.",
                    "I missed a target yesterday and feel behind."
            )
    );

    private final String displayName;
    private final String styleLabel;
    private final String description;
    private final String iconClass;
    private final String cssClass;
    private final List<String> starterPrompts;

    CoachPersona(String displayName,
                 String styleLabel,
                 String description,
                 String iconClass,
                 String cssClass,
                 List<String> starterPrompts) {
        this.displayName = displayName;
        this.styleLabel = styleLabel;
        this.description = description;
        this.iconClass = iconClass;
        this.cssClass = cssClass;
        this.starterPrompts = starterPrompts;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getStyleLabel() {
        return styleLabel;
    }

    public String getDescription() {
        return description;
    }

    public String getIconClass() {
        return iconClass;
    }

    public String getCssClass() {
        return cssClass;
    }

    public List<String> getStarterPrompts() {
        return starterPrompts;
    }

    public static CoachPersona fromParam(String raw) {
        if (raw == null || raw.isBlank()) {
            return TRAINER;
        }
        try {
            return CoachPersona.valueOf(raw.trim().toUpperCase());
        } catch (IllegalArgumentException ex) {
            return TRAINER;
        }
    }
}
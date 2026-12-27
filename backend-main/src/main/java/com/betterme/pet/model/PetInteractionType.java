package com.betterme.pet.model;

public enum PetInteractionType {
    PAT("Pat"),
    PLAY("Play"),
    ENCOURAGE("Encourage");

    private final String label;

    PetInteractionType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

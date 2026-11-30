package com.evefarm.model;

public enum CharacterRole {
    INDUSTRY("Industry", "Builds and invents: the Industry calculator starts with this character's skills"),
    SELLING("Selling", "Sells what you make: its sales tax and broker fee count in Industry, LP Store and LP Sales");

    private final String label;
    private final String description;

    CharacterRole(String label, String description) {
        this.label = label;
        this.description = description;
    }

    public String label() {
        return label;
    }

    public String description() {
        return description;
    }
}

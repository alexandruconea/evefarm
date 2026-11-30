package com.evefarm.model;

public enum TechLevel {
    TECH_I("T1"),
    TECH_II("T2"),
    TECH_III("T3"),
    FACTION("Faction"),
    STORYLINE("Storyline"),
    OTHER("Other");

    private final String label;

    TechLevel(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public static TechLevel of(String metaGroup) {
        if (metaGroup == null || metaGroup.isBlank()) {
            return TECH_I;
        }
        return switch (metaGroup) {
            case "Tech I", "Structure Tech I" -> TECH_I;
            case "Tech II", "Structure Tech II" -> TECH_II;
            case "Tech III" -> TECH_III;
            case "Faction", "Structure Faction" -> FACTION;
            case "Storyline" -> STORYLINE;
            default -> OTHER;
        };
    }

    @Override
    public String toString() {
        return label;
    }
}

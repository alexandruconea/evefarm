package com.evefarm.model;

public enum StationService {
    REPAIR(13, "Repair shop"),
    CLONE_BAY(10, "Clone bay"),
    REPROCESSING(5, "Reprocessing"),
    MANUFACTURING(14, "Manufacturing"),
    RESEARCH(15, "Research"),
    MARKET(7, "Market"),
    FITTING(17, "Fitting"),
    INSURANCE(21, "Insurance"),
    SECURITY_OFFICE(27, "Security office"),
    LP_STORE(25, "LP store"),
    OFFICES(23, "Offices");

    private final int id;
    private final String label;

    StationService(int id, String label) {
        this.id = id;
        this.label = label;
    }

    public int id() {
        return id;
    }

    public String label() {
        return label;
    }
}

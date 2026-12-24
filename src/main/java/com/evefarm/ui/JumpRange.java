package com.evefarm.ui;

enum JumpRange {
    OFF("Off", 0),
    SUPERCAPITALS("Supercarrier, Titan", 6),
    CAPITALS("Carrier, Dreadnought, Force Auxiliary", 7),
    BLACK_OPS("Black Ops, Lancer Dreadnought", 8),
    FREIGHTERS("Jump Freighter, Rorqual", 10);

    private final String ships;
    private final int lightYears;

    JumpRange(String ships, int lightYears) {
        this.ships = ships;
        this.lightYears = lightYears;
    }

    int lightYears() {
        return lightYears;
    }

    String ships() {
        return ships;
    }

    @Override
    public String toString() {
        return this == OFF ? ships : lightYears + " ly - " + ships;
    }
}

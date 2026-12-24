package com.evefarm.ui;

enum JumpRange {
    OFF("Off", 0),
    SUPERCAPITALS("Supercarrier, Titan", 6),
    CAPITALS("Carrier, Dreadnought, Force Auxiliary", 7),
    COMMAND_CARRIERS("Command Carrier", 7.5),
    BLACK_OPS("Black Ops, Lancer Dreadnought", 8),
    FREIGHTERS("Jump Freighter, Rorqual", 10);

    private final String ships;
    private final double lightYears;

    JumpRange(String ships, double lightYears) {
        this.ships = ships;
        this.lightYears = lightYears;
    }

    double lightYears() {
        return lightYears;
    }

    String ships() {
        return ships;
    }

    @Override
    public String toString() {
        return this == OFF ? ships : JumpText.range(lightYears) + " - " + ships;
    }
}

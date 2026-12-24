package com.evefarm.model;

public record JumpDrive(JumpShip ship, JumpSkills skills, Economizers economizers) {

    private static final double RANGE_PER_LEVEL = 0.2;
    private static final double FUEL_PER_LEVEL = 0.1;
    private static final double ROUNDING = 1e-6;

    public double range() {
        return ship.range() * (1 + RANGE_PER_LEVEL * skills.calibration());
    }

    public double fuelPerLightYear() {
        return ship.fuelPerLightYear() * (1 - FUEL_PER_LEVEL * skills.conservation())
                * (1 - ship.fuelSaving() * skills.freighters())
                * economizers.atMost(ship.economizerSlots()).fuelShare();
    }

    public long fuel(double lightYears) {
        return (long) Math.ceil(lightYears * fuelPerLightYear() - ROUNDING);
    }
}

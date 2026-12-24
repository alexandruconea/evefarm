package com.evefarm.model;

import java.util.Locale;

public record StarSystem(long id, String name, double security, long constellationId, String constellation,
                         long regionId, String region, double mapX, double mapY, double x, double y, double z) {

    private static final double HIGH_SECURITY = 0.45;
    private static final double METERS_PER_LIGHT_YEAR = 9_460_730_472_580_800.0;

    public boolean isHighSecurity() {
        return security >= HIGH_SECURITY;
    }

    public boolean isNullSecurity() {
        return security <= 0;
    }

    public String securityText() {
        return String.format(Locale.US, "%.1f", SolarSystem.rounded(security));
    }

    public double lightYearsTo(StarSystem other) {
        return Math.sqrt(Math.pow(x - other.x, 2) + Math.pow(y - other.y, 2) + Math.pow(z - other.z, 2))
                / METERS_PER_LIGHT_YEAR;
    }
}

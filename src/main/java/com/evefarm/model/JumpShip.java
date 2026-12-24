package com.evefarm.model;

import java.util.List;
import java.util.Set;

public record JumpShip(int typeId, String name, int groupId, String group, double range, Fuel fuel,
                       double fuelPerLightYear, double fuelSaving, double fuelBay, double fatigueShare, int lowSlots,
                       boolean allowedInHighSecurity, List<SkillRequirement> skills) {

    private static final int CAPITAL_INDUSTRIAL_SHIP = 883;
    private static final int BLACK_OPS = 898;
    private static final int JUMP_FREIGHTER = 902;

    public record Fuel(int typeId, String name, double volume) {
    }

    public long fuelBaySize() {
        return fuel.volume() <= 0 ? 0 : Math.round(fuelBay / fuel.volume());
    }

    public int economizerSlots() {
        return Set.of(CAPITAL_INDUSTRIAL_SHIP, JUMP_FREIGHTER).contains(groupId) ? lowSlots : 0;
    }

    public boolean jumpsToCovertCynos() {
        return groupId == BLACK_OPS;
    }
}

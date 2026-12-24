package com.evefarm.model;

import java.util.ArrayList;
import java.util.List;

public record JumpTrip(List<Jump> jumps) {

    public static final JumpTrip NONE = new JumpTrip(List.of());

    public record Jump(double lightYears, long fuel, boolean refuelFirst, JumpRest rest) {
    }

    public static JumpTrip of(JumpDrive drive, List<Double> lightYears, double fatigueBefore) {
        List<JumpRest> rests = JumpRest.after(lightYears, drive.ship().fatigueShare(), fatigueBefore);
        List<Jump> jumps = new ArrayList<>();
        long left = drive.ship().fuelBaySize();
        for (int i = 0; i < rests.size(); i++) {
            long fuel = drive.fuel(lightYears.get(i));
            boolean refuel = fuel > left;
            left = (refuel ? drive.ship().fuelBaySize() : left) - fuel;
            jumps.add(new Jump(lightYears.get(i), fuel, refuel, rests.get(i)));
        }
        return new JumpTrip(List.copyOf(jumps));
    }

    public double lightYears() {
        return jumps.stream().mapToDouble(Jump::lightYears).sum();
    }

    public long fuel() {
        return jumps.stream().mapToLong(Jump::fuel).sum();
    }

    public double waiting() {
        return jumps.stream().limit(Math.max(0, jumps.size() - 1)).mapToDouble(jump -> jump.rest().cooldown()).sum();
    }

    public double fatigue() {
        return jumps.isEmpty() ? 0 : jumps.getLast().rest().fatigue();
    }
}

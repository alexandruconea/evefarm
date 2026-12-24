package com.evefarm.model;

import java.util.LinkedHashMap;
import java.util.Map;

public record ValueSummary(Map<String, Double> parts, Today today, Item bestAsset, Item bestShip, Item bestModule) {

    public record Item(int typeId, String name, double value) {
    }

    public record Today(double isk, long lp, double targetIskPerLp) {

        public double lpValue() {
            return targetIskPerLp > 0 ? lp * targetIskPerLp : 0;
        }

        public double total() {
            return isk + lpValue();
        }
    }

    public double total() {
        return parts.values().stream().mapToDouble(Double::doubleValue).sum();
    }

    public double part(String name) {
        return parts.getOrDefault(name, 0.0);
    }

    public ValueSummary with(ValueSummary other) {
        Map<String, Double> together = new LinkedHashMap<>(parts);
        other.parts.forEach((name, value) -> together.merge(name, value, Double::sum));
        return new ValueSummary(together, today, bestAsset, bestShip, bestModule);
    }
}

package com.evefarm.model;

public record Economizers(int count, Kind kind) {

    public static final Economizers NONE = new Economizers(0, Kind.PROTOTYPE);
    private static final double STACKING = 2.67;

    public enum Kind {
        LIMITED("Limited", 0.04),
        EXPERIMENTAL("Experimental", 0.07),
        PROTOTYPE("Prototype", 0.10);

        private final String label;
        private final double saving;

        Kind(String label, double saving) {
            this.label = label;
            this.saving = saving;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public Economizers atMost(int slots) {
        return new Economizers(Math.min(count, slots), kind);
    }

    public double fuelShare() {
        double share = 1;
        for (int i = 0; i < count; i++) {
            share *= 1 - kind.saving * Math.exp(-Math.pow(i / STACKING, 2));
        }
        return share;
    }
}

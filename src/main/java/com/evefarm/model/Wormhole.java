package com.evefarm.model;

import java.time.Instant;

public record Wormhole(long hub, String hubName, String hubSignature, long system, String signature, Size size,
                       Instant closesAt) {

    public static final long THERA = 31_000_005L;
    public static final long TURNUR = 30_002_086L;

    public enum Size {
        SMALL("destroyers"), MEDIUM("battlecruisers"), LARGE("battleships"), XLARGE("freighters"),
        CAPITAL("capitals"), UNKNOWN("size unknown");

        private final String largestShips;

        Size(String largestShips) {
            this.largestShips = largestShips;
        }

        public String largestShips() {
            return largestShips;
        }
    }

    public String signatureIn(long from) {
        return from == hub ? hubSignature : signature;
    }
}

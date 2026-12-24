package com.evefarm.model;

import com.evefarm.model.Wormhole.Size;

import java.time.Instant;

public final class WormholeFixture {

    public static final Instant CLOSES = Instant.parse("2099-01-01T12:00:00Z");

    public static Wormhole fromThera(long system, String signatureInThera, String signature) {
        return new Wormhole(Wormhole.THERA, "Thera", signatureInThera, system, signature, Size.LARGE, CLOSES);
    }

    public static Wormhole fromTurnur(long turnur, long system) {
        return new Wormhole(turnur, "Turnur", "TUR-001", system, "OUT-001", Size.MEDIUM, CLOSES);
    }

    private WormholeFixture() {
    }
}

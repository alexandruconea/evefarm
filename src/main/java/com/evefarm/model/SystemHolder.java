package com.evefarm.model;

import java.time.Instant;

public record SystemHolder(long ownerId, Double defense, Instant vulnerableFrom, Instant vulnerableUntil) {

    public static SystemHolder faction(long factionId) {
        return new SystemHolder(factionId, null, null, null);
    }
}

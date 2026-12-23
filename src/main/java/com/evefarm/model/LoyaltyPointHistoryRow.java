package com.evefarm.model;

public record LoyaltyPointHistoryRow(
        long characterId,
        String characterName,
        String corporationName,
        long loyaltyPoints,
        Long change,
        String recordedAt
) {
}

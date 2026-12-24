package com.evefarm.model;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.ToDoubleFunction;

public record TrackerSnapshot(
        long characterId,
        Instant capturedAt,
        double walletBalance,
        double assetsValue,
        double implantsValue,
        double sellOrdersValue,
        double escrowValue,
        double escrowToCoverValue,
        double manufacturingValue,
        double contractCollateralValue,
        double contractsValue,
        long skillPoints,
        double skillPointValue,
        double lpValue,
        double totalValue,
        boolean corporation
) {

    public static final String WALLET = "Wallet Balance";
    public static final String ASSETS = "Assets";
    public static final String SELL_ORDERS = "Sell Orders";
    public static final Map<String, ToDoubleFunction<TrackerSnapshot>> VALUE_PARTS = valueParts();

    private static Map<String, ToDoubleFunction<TrackerSnapshot>> valueParts() {
        Map<String, ToDoubleFunction<TrackerSnapshot>> parts = new LinkedHashMap<>();
        parts.put(WALLET, TrackerSnapshot::walletBalance);
        parts.put(ASSETS, TrackerSnapshot::assetsValue);
        parts.put("Implants", TrackerSnapshot::implantsValue);
        parts.put(SELL_ORDERS, TrackerSnapshot::sellOrdersValue);
        parts.put("Escrows", TrackerSnapshot::escrowValue);
        parts.put("Manufacturing", TrackerSnapshot::manufacturingValue);
        parts.put("Contract Collateral", TrackerSnapshot::contractCollateralValue);
        parts.put("Contracts", TrackerSnapshot::contractsValue);
        parts.put("Skill Points", TrackerSnapshot::skillPointValue);
        parts.put("LP Value", TrackerSnapshot::lpValue);
        return Collections.unmodifiableMap(parts);
    }

    public static TrackerSnapshot of(long characterId, Instant capturedAt,
                                      double walletBalance, double assetsValue, double implantsValue,
                                      double sellOrdersValue, double escrowValue, double escrowToCoverValue,
                                      double manufacturingValue, double contractCollateralValue,
                                      double contractsValue, long skillPoints, double skillPointValue,
                                      double lpValue) {
        double total = walletBalance + assetsValue + implantsValue + sellOrdersValue
                + escrowValue + manufacturingValue + contractCollateralValue + contractsValue
                + skillPointValue + lpValue;
        return new TrackerSnapshot(characterId, capturedAt, walletBalance, assetsValue, implantsValue,
                sellOrdersValue, escrowValue, escrowToCoverValue, manufacturingValue, contractCollateralValue,
                contractsValue, skillPoints, skillPointValue, lpValue, total, false);
    }

    public static TrackerSnapshot ofCorporation(long corporationId, Instant capturedAt, double walletBalance,
                                                double assetsValue, double sellOrdersValue, double escrowValue,
                                                double escrowToCoverValue, double manufacturingValue,
                                                double contractCollateralValue, double contractsValue) {
        double total = walletBalance + assetsValue + sellOrdersValue + escrowValue + manufacturingValue
                + contractCollateralValue + contractsValue;
        return new TrackerSnapshot(corporationId, capturedAt, walletBalance, assetsValue, 0, sellOrdersValue,
                escrowValue, escrowToCoverValue, manufacturingValue, contractCollateralValue, contractsValue, 0, 0, 0,
                total, true);
    }
}

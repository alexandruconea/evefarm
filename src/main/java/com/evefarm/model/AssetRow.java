package com.evefarm.model;

public record AssetRow(
        long itemId,
        long characterId,
        String characterName,
        int typeId,
        String typeName,
        String groupName,
        String categoryName,
        long quantity,
        Place place,
        String containerName,
        String locationFlag,
        boolean singleton,
        double volume,
        double unitPrice,
        double totalValue,
        boolean corporation
) {

    public record Place(Long id, String name, Long typeId) {
    }

    public double totalVolume() {
        return volume * quantity;
    }
}

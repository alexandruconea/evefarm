package com.evefarm.model;

public record BlueprintChoice(int blueprintId, String productName, String groupName, String categoryName,
                              String metaGroup) {

    public BlueprintChoice(int blueprintId, String productName, String groupName) {
        this(blueprintId, productName, groupName, null, null);
    }

    public TechLevel techLevel() {
        return TechLevel.of(metaGroup);
    }

    @Override
    public String toString() {
        return productName;
    }
}

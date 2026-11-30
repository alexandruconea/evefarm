package com.evefarm.model;

public record IndustryType(int typeId, String name, String groupName, String categoryName, boolean published,
                           String metaGroup) {

    public IndustryType(int typeId, String name, String groupName, String categoryName, boolean published) {
        this(typeId, name, groupName, categoryName, published, null);
    }
}

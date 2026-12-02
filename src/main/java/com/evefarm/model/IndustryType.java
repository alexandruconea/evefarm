package com.evefarm.model;

public record IndustryType(int typeId, String name, String groupName, String categoryName, boolean published,
                           String metaGroup, int groupId, int categoryId) {

    public IndustryType(int typeId, String name, String groupName, String categoryName, boolean published) {
        this(typeId, name, groupName, categoryName, published, null, 0, 0);
    }
}

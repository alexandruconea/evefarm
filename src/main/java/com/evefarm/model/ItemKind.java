package com.evefarm.model;

public record ItemKind(int groupId, int categoryId) {

    public static final ItemKind UNKNOWN = new ItemKind(0, 0);
}

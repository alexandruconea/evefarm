package com.evefarm.model;

import java.util.Set;

public record StructureRig(int typeId, String name, int family, Size size, boolean reaction, double material,
                           double time, double highSec, double lowSec, double nullSec, Set<Integer> categories,
                           Set<Integer> groups, String covers) {

    public enum Size {
        M, L, XL
    }

    public StructureRig {
        categories = Set.copyOf(categories);
        groups = Set.copyOf(groups);
    }

    public boolean affects(ItemKind kind) {
        return kind != null && (groups.contains(kind.groupId()) || categories.contains(kind.categoryId()));
    }

    public String label() {
        return name.replaceFirst("^Standup (M|L|XL)-Set ", "")
                .replace(" Manufacturing", "")
                .replace("Material Efficiency", "ME")
                .replace("Time Efficiency", "TE");
    }

    @Override
    public String toString() {
        return label();
    }
}

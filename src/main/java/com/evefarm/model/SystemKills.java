package com.evefarm.model;

public record SystemKills(int ships, int pods, int npcs) {

    public static final SystemKills NONE = new SystemKills(0, 0, 0);
}

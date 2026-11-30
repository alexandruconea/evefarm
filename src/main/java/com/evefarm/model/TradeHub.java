package com.evefarm.model;

public enum TradeHub {
    JITA("Jita", 60_003_760L, 30_000_142L, 10_000_002L, 1_000_035L, 500_001L),
    AMARR("Amarr", 60_008_494L, 30_002_187L, 10_000_043L, 1_000_086L, 500_003L),
    DODIXIE("Dodixie", 60_011_866L, 30_002_659L, 10_000_032L, 1_000_120L, 500_004L),
    HEK("Hek", 60_005_686L, 30_002_053L, 10_000_042L, 1_000_057L, 500_002L),
    RENS("Rens", 60_004_588L, 30_002_510L, 10_000_030L, 1_000_049L, 500_002L);

    private final String label;
    private final long stationId;
    private final long systemId;
    private final long regionId;
    private final long corporationId;
    private final long factionId;

    TradeHub(String label, long stationId, long systemId, long regionId, long corporationId, long factionId) {
        this.label = label;
        this.stationId = stationId;
        this.systemId = systemId;
        this.regionId = regionId;
        this.corporationId = corporationId;
        this.factionId = factionId;
    }

    public String label() {
        return label;
    }

    public long stationId() {
        return stationId;
    }

    public long systemId() {
        return systemId;
    }

    public long regionId() {
        return regionId;
    }

    public long corporationId() {
        return corporationId;
    }

    public long factionId() {
        return factionId;
    }

    @Override
    public String toString() {
        return label;
    }
}

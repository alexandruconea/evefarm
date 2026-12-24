package com.evefarm.model;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class StarMapFixture {

    public static final long JITA = 30_000_142L;
    public static final long PERIMETER = 30_000_144L;
    public static final long NIYABAINEN = 30_000_143L;
    public static final long URLEN = 30_000_139L;
    public static final long AHBAZON = 30_005_196L;
    public static final long ASHAB = 30_003_491L;
    public static final long AMARR = 30_002_187L;
    public static final long HOME_IN_DELVE = 30_004_759L;
    public static final long JITA_STATION = 60_003_760L;
    public static final long JITA_WAREHOUSE = 60_000_361L;
    public static final long JITA_REFINERY = 60_000_454L;
    public static final long AMARR_STATION = 60_008_494L;
    public static final long THE_FORGE = 10_000_002L;
    public static final long DOMAIN = 10_000_043L;
    public static final long GENESIS = 10_000_067L;
    public static final long DELVE = 10_000_060L;

    private static final Map<String, Long> REGIONS = Map.of("The Forge", THE_FORGE, "Domain", DOMAIN, "Genesis",
            GENESIS, "Delve", DELVE, "Pochven", 10_000_070L, "Yasna Zakh", 10_001_000L);
    private static final StarMap.Owner CALDARI_NAVY = new StarMap.Owner(1_000_035L, "Caldari Navy", 500_001L,
            "Caldari State");
    private static final double CELL = 6.0e15;
    private static final double LIGHT_YEAR = 9_460_730_472_580_800.0;

    public static StarSystem system(long id, String name, double security, String constellation, String region,
                                    double column, double row) {
        return new StarSystem(id, name, security, 20_000_000L + Math.floorMod(constellation.hashCode(), 1_000_000),
                constellation, REGIONS.getOrDefault(region, 12_000_000L), region, column * CELL, 0 - row * CELL,
                column * LIGHT_YEAR, 0, row * LIGHT_YEAR);
    }

    public static StarMap newEden() {
        return new StarMap(List.of(
                system(JITA, "Jita", 0.946, "Kimotoro", "The Forge", 0, 0),
                system(PERIMETER, "Perimeter", 0.949, "Kimotoro", "The Forge", 1, 0),
                system(NIYABAINEN, "Niyabainen", 0.949, "Kimotoro", "The Forge", 0, 1),
                system(URLEN, "Urlen", 0.949, "Kimotoro", "The Forge", 1, 2),
                system(AHBAZON, "Ahbazon", 0.421, "Antem", "Genesis", 5, 3),
                system(ASHAB, "Ashab", 0.909, "Ashab's", "Domain", 8, 7),
                system(AMARR, "Amarr", 0.949, "Throne Worlds", "Domain", 9, 7),
                system(HOME_IN_DELVE, "1DQ1-A", -0.386, "O-EIMK", "Delve", 20, 20)),
                List.of(new StarMap.Gate(JITA, PERIMETER), new StarMap.Gate(PERIMETER, AHBAZON),
                        new StarMap.Gate(AHBAZON, AMARR), new StarMap.Gate(JITA, NIYABAINEN),
                        new StarMap.Gate(NIYABAINEN, URLEN), new StarMap.Gate(URLEN, ASHAB),
                        new StarMap.Gate(ASHAB, AMARR)),
                List.of(station(JITA_STATION, JITA, "Jita IV - Moon 4 - Caldari Navy Assembly Plant", CALDARI_NAVY),
                        station(JITA_WAREHOUSE, JITA, "Jita IV - Moon 11 - Caldari Navy Logistic Support",
                                CALDARI_NAVY),
                        station(JITA_REFINERY, JITA, "Jita V - Moon 2 - Caldari Steel Refinery",
                                new StarMap.Owner(1_000_038L, "Caldari Steel", 500_001L, "Caldari State")),
                        station(AMARR_STATION, AMARR, "Amarr VIII (Oris) - Emperor Family Academy",
                                new StarMap.Owner(1_000_086L, "Emperor Family", 500_003L, "Amarr Empire"))));
    }

    private static StarMap.Station station(long id, long system, String name, StarMap.Owner owner) {
        return new StarMap.Station(id, system, name, 1_529L, owner,
                Set.of(StationService.REPAIR, StationService.MARKET, StationService.LP_STORE));
    }

    private StarMapFixture() {
    }
}

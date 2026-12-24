package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.StarMapDao.Owned;
import com.evefarm.model.AssetEntry;
import com.evefarm.model.Corporation;
import com.evefarm.model.ParsedKill;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarMapFixture;
import com.evefarm.model.StarSystem;
import com.evefarm.model.StationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.AMARR_STATION;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.JITA_STATION;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static com.evefarm.model.StarMapFixture.system;
import static org.junit.jupiter.api.Assertions.assertEquals;

class StarMapDaoTest {

    private static final long PILOT = 90_000_001L;
    private static final long REMOVED_PILOT = 90_000_002L;
    private static final long CORPORATION = 98_000_001L;
    private static final long UNKNOWN_STRUCTURE = 1_035_466_617_946L;

    private Database database;
    private StarMapDao dao;

    @BeforeEach
    void setUp() {
        database = new Database(":memory:");
        MigrationRunner.run(database);
        CharacterDao characters = new CharacterDao(database);
        characters.upsert(PILOT, "Hauler", List.of(), "owner");
        characters.upsert(REMOVED_PILOT, "Sold", List.of(), "other owner");
        dao = new StarMapDao(database);
    }

    @Test
    void theSavedMapIsReadBackWhole() {
        StarMap map = StarMapFixture.newEden();
        dao.replaceAll(map.systems(), List.of(new StarMap.Gate(JITA, PERIMETER)), map.stations());

        StarMap read = dao.load();

        assertEquals(map.systems().stream().sorted(Comparator.comparingLong(StarSystem::id)).toList(),
                read.systems());
        assertEquals(map.stations().stream().sorted(Comparator.comparingLong(StarMap.Station::id)).toList(),
                read.stations());
        assertEquals(1, read.links().size());
        assertEquals(read.indexOf(PERIMETER), read.neighbors(read.indexOf(JITA))[0]);
    }

    @Test
    void aStationAboutWhichLittleIsKnownIsKeptToo() {
        StarMap.Station bare = new StarMap.Station(1, JITA, "Jita - Wreck", null, null, Set.of());
        StarMap.Station free = new StarMap.Station(2, JITA, "Jita - Outpost", 1_529L,
                new StarMap.Owner(1_000_438L, "Deathless Custodians", null, null), Set.of(StationService.OFFICES));
        StarMap map = StarMapFixture.newEden();

        dao.replaceAll(map.systems(), List.of(), List.of(bare, free));

        assertEquals(List.of(bare, free), dao.load().stations());
    }

    @Test
    void aNewMapReplacesTheOldOne() {
        StarMap map = StarMapFixture.newEden();
        dao.replaceAll(map.systems(), List.of(new StarMap.Gate(JITA, PERIMETER)), map.stations());
        StarSystem renamed = system(JITA, "New Jita", 0.9, "Kimotoro", "The Forge", 0, 0);

        dao.replaceAll(List.of(renamed), List.of(), List.of());

        StarMap read = dao.load();
        assertEquals(List.of(renamed), read.systems());
        assertEquals(List.of(), read.links());
        assertEquals(List.of(), read.stations());
    }

    @Test
    void whatYourCharactersAndCorporationsOwnIsAddedUpByPlace() {
        LocationCacheDao locations = new LocationCacheDao(database);
        locations.upsert(JITA_STATION, "Jita IV - Moon 4 - Caldari Navy Assembly Plant", "station", JITA);
        locations.upsert(AMARR_STATION, "Amarr VIII (Oris) - Emperor Family Academy", "station", AMARR);
        locations.upsert(UNKNOWN_STRUCTURE, "Structure #1035466617946", "structure", null);
        AssetDao assets = new AssetDao(database);
        assets.replaceForCharacter(PILOT, List.of(asset(1, JITA_STATION, 100), asset(2, JITA_STATION, 20),
                asset(3, AMARR_STATION, 7), asset(4, UNKNOWN_STRUCTURE, 1_000)));
        new CharacterDao(database).remove(REMOVED_PILOT);
        assets.replaceForCharacter(REMOVED_PILOT, List.of(asset(5, JITA_STATION, 5_000)));
        CorporationDao corporations = new CorporationDao(database);
        corporations.saveCorporation(new Corporation(CORPORATION, "Deep Core Mining", "DCM"));
        corporations.replaceAssets(CORPORATION, List.of(asset(6, JITA_STATION, 3)));

        assertEquals(Set.of(new Owned(JITA_STATION, JITA, 123), new Owned(AMARR_STATION, AMARR, 7)),
                Set.copyOf(dao.assetValues()));
    }

    @Test
    void theKillsOfYourCharactersAreCountedBySystem() {
        KillDao kills = new KillDao(database);
        kills.saveFromLog(PILOT, List.of(kill("Sosh"), kill("Sosh"), kill("Jita"), kill(null)));
        kills.saveFromLog(REMOVED_PILOT, List.of(kill("Sosh")));
        new CharacterDao(database).remove(REMOVED_PILOT);

        assertEquals(Map.of("Sosh", 2, "Jita", 1), dao.npcKillsBySystem());
    }

    private static AssetEntry asset(long itemId, long locationId, double value) {
        return new AssetEntry(itemId, 34, 1, locationId, "Hangar", false, false, null, null, value, value);
    }

    private static ParsedKill kill(String system) {
        return new ParsedKill(Instant.parse("2026-12-23T12:00:00Z"), "Pithi Destructor", "Guristas", system,
                120_000.0);
    }
}

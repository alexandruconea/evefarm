package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.AssetDao;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.db.dao.KillDao;
import com.evefarm.db.dao.LocationCacheDao;
import com.evefarm.db.dao.SettingsDao;
import com.evefarm.db.dao.StarMapDao;
import com.evefarm.esi.FuzzworkApi;
import com.evefarm.model.AssetEntry;
import com.evefarm.model.ParsedKill;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.StationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static com.evefarm.model.StarMapFixture.AMARR;
import static com.evefarm.model.StarMapFixture.JITA;
import static com.evefarm.model.StarMapFixture.JITA_STATION;
import static com.evefarm.model.StarMapFixture.PERIMETER;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class StarMapServiceTest {

    private static final Instant START = Instant.parse("2026-12-23T12:00:00Z");
    private static final Instant A_MONTH_LATER = START.plus(Duration.ofDays(31));
    private static final String SYSTEMS = """
            regionID,constellationID,solarSystemID,solarSystemName,x,y,z,security,position2Dx,position2Dy
            10000002,20000020,30000142,Jita,1,2,3,0.945913,60,70
            10000002,20000020,30000144,Perimeter,4,5,6,0.949,,
            10000043,20000322,30002187,Amarr,7,8,9,0.949,80,90
            10000004,20000050,30000300,Jove System,1,1,1,-1,1,1
            11000001,21000001,31000001,J105443,1,1,1,-0.99,1,1
            """;
    private static final String CONSTELLATIONS = """
            constellationID,constellationName
            20000020,Kimotoro
            20000322,Throne Worlds
            """;
    private static final String REGIONS = """
            regionID,regionName
            10000002,The Forge
            """;
    private static final String GATES = """
            fromSolarSystemID,toSolarSystemID
            30000142,30000144
            30000144,30000142
            30000142,30000300
            """;
    private static final String STATIONS = """
            stationID,operationID,stationTypeID,corporationID,solarSystemID,stationName
            60003760,14,52678,1000035,30000142,Jita 4 - Moon 4 - Caldari Navy Assembly Plant
            60015187,121,,1000438,30002187,Amarr - Deathless Custodians - The Fulcrum
            60000001,14,52678,1000035,30000300,Jove Station
            """;
    private static final String SERVICES = """
            operationID,serviceID
            14,7
            14,13
            14,9999
            26,10
            """;
    private static final String CORPORATIONS = """
            corporationID,corporationName,factionID
            1000035,Caldari Navy,500001
            """;
    private static final String FACTIONS = """
            factionID,factionName
            500001,Caldari State
            """;
    private static final Map<String, String> FILES = Map.of("mapSolarSystems.csv", SYSTEMS,
            "mapConstellations.csv", CONSTELLATIONS, "mapRegions.csv", REGIONS, "mapSolarSystemJumps.csv", GATES,
            "staStations.csv", STATIONS, "staOperationServices.csv", SERVICES, "crpNPCCorporations.csv", CORPORATIONS,
            "chrFactions.csv", FACTIONS);

    private final FuzzworkApi api = mock(FuzzworkApi.class);
    private final Clock clock = mock(Clock.class);
    private Database database;
    private StarMapService service;

    @BeforeEach
    void setUp() {
        database = new Database(":memory:");
        MigrationRunner.run(database);
        FILES.forEach(this::answer);
        now(START);
        service = service(api);
    }

    private void answer(String file, String csv) {
        doReturn(csv).when(api).fetchStaticDataCsv(file);
    }

    private void now(Instant time) {
        when(clock.instant()).thenReturn(time);
    }

    private StarMapService service(FuzzworkApi source) {
        return new StarMapService(source, new StarMapDao(database), new SettingsDao(database), clock);
    }

    private void downloaded(int count) {
        verify(api, times(count)).fetchStaticDataCsv("mapSolarSystems.csv");
    }

    @Test
    void theMapHoldsTheSystemsYouCanFlyToThroughStargates() {
        StarMap map = StarMapService.parse(FILES);

        assertEquals(List.of("Jita", "Perimeter", "Amarr"), map.systems().stream().map(StarSystem::name).toList());
        assertEquals(new StarSystem(JITA, "Jita", 0.945913, 20_000_020, "Kimotoro", 10_000_002, "The Forge",
                60, 70, 1, 2, 3), map.system(0));
        assertEquals("#10000043", map.find(AMARR).orElseThrow().region());
        assertEquals(1, map.links().size());
        assertArrayEquals(new int[]{map.indexOf(PERIMETER)}, map.neighbors(map.indexOf(JITA)));
    }

    @Test
    void aStationComesWithItsKindItsOwnerAndItsServices() {
        assertEquals(List.of(
                new StarMap.Station(JITA_STATION, JITA, "Jita IV - Moon 4 - Caldari Navy Assembly Plant", 52_678L,
                        new StarMap.Owner(1_000_035, "Caldari Navy", 500_001L, "Caldari State"),
                        Set.of(StationService.MARKET, StationService.REPAIR)),
                new StarMap.Station(60_015_187, AMARR, "Amarr - Deathless Custodians - The Fulcrum", null, null,
                        Set.of())),
                StarMapService.parse(FILES).stations());
    }

    @Test
    void aSystemWithoutAPlaceOnTheFlatMapIsShownWhereItReallyIs() {
        StarSystem perimeter = StarMapService.parse(FILES).find(PERIMETER).orElseThrow();

        assertEquals(4, perimeter.mapX());
        assertEquals(6, perimeter.mapY());
    }

    @Test
    void stationsAreNamedTheWayEveNamesThem() {
        assertEquals("1DQ1-A X - Moon 1 - Sanctuary", StarMapService.asInEve("1DQ1-A 10 - Moon 1 - Sanctuary"));
        assertEquals("Akkilen XIV", StarMapService.asInEve("Akkilen 14"));
        assertEquals("Amarr VIII (Oris) - Moon 3 - Academy",
                StarMapService.asInEve("Amarr VIII (Oris) - Moon 3 - Academy"));
        assertEquals("Zarzakh - Deathless Custodians - The Fulcrum",
                StarMapService.asInEve("Zarzakh - Deathless Custodians - The Fulcrum"));
    }

    @Test
    void theMapIsDownloadedAgainOnlyAfterAMonth() {
        assertEquals(3, service.refreshIfStale().orElseThrow().size());
        now(START.plus(Duration.ofDays(29)));
        assertTrue(service.refreshIfStale().isEmpty());
        downloaded(1);

        now(A_MONTH_LATER);
        assertTrue(service.refreshIfStale().isPresent());
        downloaded(2);
    }

    @Test
    void theSavedMapOpensWithoutTheInternet() {
        service.refreshIfStale();
        FuzzworkApi offline = mock(FuzzworkApi.class);

        StarMap saved = service(offline).saved();

        assertEquals(3, saved.size());
        assertEquals(1, saved.links().size());
        verifyNoInteractions(offline);
    }

    @Test
    void afterAFailedDownloadTheOldMapStaysAndAnotherTryIsMadeAnHourLater() {
        service.refreshIfStale();
        doThrow(new IllegalStateException("offline")).when(api).fetchStaticDataCsv("mapRegions.csv");
        now(A_MONTH_LATER);

        assertTrue(service.refreshIfStale().isEmpty());
        assertTrue(service.refreshIfStale().isEmpty());
        assertEquals(3, service.saved().size());
        downloaded(2);

        answer("mapRegions.csv", REGIONS);
        now(A_MONTH_LATER.plus(StarMapService.RETRY_AFTER).plusSeconds(1));
        assertTrue(service.refreshIfStale().isPresent());
        downloaded(3);
    }

    @Test
    void withoutASavedMapAFailedDownloadIsReportedAndCanBeTriedAgainAtOnce() {
        doThrow(new IllegalStateException("offline")).when(api).fetchStaticDataCsv("mapRegions.csv");
        assertThrows(IllegalStateException.class, service::refreshIfStale);

        answer("mapRegions.csv", REGIONS);
        assertTrue(service.refreshIfStale().isPresent());
    }

    @Test
    void anAnswerWithoutSystemsDoesNotReplaceTheSavedMap() {
        service.refreshIfStale();
        answer("mapSolarSystems.csv", "some,other,file\n1,2,3\n");
        now(A_MONTH_LATER);

        assertTrue(service.refreshIfStale().isEmpty());
        assertEquals(3, new StarMapDao(database).load().size());
    }

    @Test
    void yourKillsAreCountedInTheSystemsOnTheMap() {
        service.refreshIfStale();
        new CharacterDao(database).upsert(1, "Hunter", List.of(), "owner");
        new KillDao(database).saveFromLog(1, List.of(kill("Jita"), kill("Jita"), kill("J105443")));

        assertEquals(new StarMapService.MyData(Map.of(), Map.of(), Map.of(JITA, 2)), service.myData());
    }

    @Test
    void whatYouOwnIsKnownForASystemAndForEachStationInIt() {
        service.refreshIfStale();
        long tower = 1_030_000_000_001L;
        LocationCacheDao locations = new LocationCacheDao(database);
        locations.upsert(JITA_STATION, "Jita IV - Moon 4 - Caldari Navy Assembly Plant", "station", JITA);
        locations.upsert(tower, "Jita - Tower", "structure", JITA);
        new CharacterDao(database).upsert(1, "Hauler", List.of(), "owner");
        new AssetDao(database).replaceForCharacter(1, List.of(asset(1, JITA_STATION, 100), asset(2, tower, 20)));

        assertEquals(new StarMapService.MyData(Map.of(JITA, 120.0), Map.of(JITA_STATION, 100.0, tower, 20.0),
                Map.of()), service.myData());
    }

    private static AssetEntry asset(long itemId, long locationId, double value) {
        return new AssetEntry(itemId, 34, 1, locationId, "Hangar", false, false, null, null, value, value);
    }

    private static ParsedKill kill(String system) {
        return new ParsedKill(START, "Pithi Destructor", "Guristas", system, 120_000.0);
    }
}

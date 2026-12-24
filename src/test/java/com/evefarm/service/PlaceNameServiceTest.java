package com.evefarm.service;

import com.evefarm.auth.AuthService;
import com.evefarm.auth.LoginExpiredException;
import com.evefarm.db.Database;
import com.evefarm.db.JdbcUtil;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.AssetDao;
import com.evefarm.db.dao.CharacterDao;
import com.evefarm.db.dao.CorporationDao;
import com.evefarm.db.dao.LocationCacheDao;
import com.evefarm.db.dao.TypeCacheDao;
import com.evefarm.db.dao.WalletJournalDao;
import com.evefarm.esi.Adam4EveApi;
import com.evefarm.esi.EsiException;
import com.evefarm.esi.UniverseApi;
import com.evefarm.esi.dto.StructureDto;
import com.evefarm.esi.dto.UniverseNameDto;
import com.evefarm.model.AssetEntry;
import com.evefarm.model.JournalEntry;
import com.evefarm.model.TypeInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PlaceNameServiceTest {

    private record Saved(String name, Long system, Long type) {
    }

    private static final Instant NOW = Instant.parse("2026-12-01T12:00:00Z");
    private static final long PILOT = 2124165849L;
    private static final long ALT = 2124165850L;
    private static final long LOGGED_OUT = 2124165851L;
    private static final long HOME = 1_035_466_617_946L;
    private static final long HIDDEN = 1_035_466_617_947L;
    private static final long PERIMETER = 30000144L;
    private static final long WORMHOLE = 31009999L;
    private static final long FORTIZAR = 35833L;
    private static final long CUSTOMS_OFFICE = 2233L;
    private static final int TRITANIUM = 34;
    private static final int BACTERIA = 2393;
    private static final Map<Long, String> SYSTEMS = Map.of(PERIMETER, "Perimeter", WORMHOLE, "J123456");
    private static final String LIST = "structureID;typeID;solarSystemID;name;ownerID\n"
            + "1035466617000;35832;30000142;\"Jita - Somebody's; \"\"Home\"\"\";98000001\n";

    private final UniverseApi universe = mock(UniverseApi.class);
    private final AuthService auth = mock(AuthService.class);
    private final Adam4EveApi adam4Eve = mock(Adam4EveApi.class);
    private final Clock clock = mock(Clock.class);
    private Database database;
    private LocationCacheDao locations;
    private LocationNameCacheService names;
    private PlaceNameService service;

    @BeforeEach
    void setUp() {
        database = new Database(":memory:");
        MigrationRunner.run(database);
        CharacterDao characters = new CharacterDao(database);
        List.of(PILOT, ALT, LOGGED_OUT).forEach(id -> characters.upsert(id, "Pilot " + id, List.of(), "owner"));
        TypeCacheDao types = new TypeCacheDao(database);
        types.upsert(new TypeInfo(TRITANIUM, "Tritanium", "Mineral", "Material", 0.01), 18, 4);
        types.upsert(new TypeInfo(BACTERIA, "Bacteria", "Basic Commodities - Tier 1", "Planetary Commodities", 0.19),
                1042, 43);
        locations = new LocationCacheDao(database);
        names = new LocationNameCacheService(universe, locations);
        service = new PlaceNameService(auth, names, locations, new WalletJournalDao(database), universe, adam4Eve,
                clock);
        when(clock.instant()).thenReturn(NOW);
        when(auth.getValidAccessToken(anyLong())).thenAnswer(call -> "login of " + call.getArgument(0));
        when(adam4Eve.fetchStructures()).thenReturn(LIST);
        when(universe.getStructure(anyLong(), anyString())).thenThrow(new EsiException(403, "Forbidden"));
        when(universe.resolveNames(anyList())).thenAnswer(call -> call.<List<Long>>getArgument(0).stream()
                .map(id -> new UniverseNameDto(id, SYSTEMS.get(id), "solar_system")).toList());
        when(universe.resolveSolarSystemId(anyString())).thenAnswer(call -> SYSTEMS.entrySet().stream()
                .filter(system -> system.getValue().equals(call.getArgument(0))).map(Map.Entry::getKey).findFirst());
    }

    private void owns(long characterId, int typeId, long... places) {
        new AssetDao(database).replaceForCharacter(characterId, LongStream.of(places)
                .mapToObj(place -> asset(characterId + place, typeId, place)).toList());
        names.resolveLocations(LongStream.of(places).boxed().toList(), characterId, "login of " + characterId);
    }

    private static AssetEntry asset(long itemId, long typeId, long place) {
        return new AssetEntry(itemId, (int) typeId, 1, place, "Hangar", false, false, null, null, 5.0, 5.0);
    }

    private void paidTaxes(long characterId, String... reasons) {
        new WalletJournalDao(database).saveForCharacter(characterId, IntStream.range(0, reasons.length)
                .mapToObj(i -> new JournalEntry(i, "2026-11-20T10:00:00Z", "planetary_export_tax", -5400, 0, "",
                        reasons[i], (int) characterId, 98000001, 0, null)).toList());
    }

    private Saved saved(long place) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "SELECT name, system_id, type_id FROM location_cache WHERE location_id = ?")) {
            ps.setLong(1, place);
            try (ResultSet rs = ps.executeQuery()) {
                return new Saved(rs.getString("name"), JdbcUtil.getNullableLong(rs, "system_id"),
                        JdbcUtil.getNullableLong(rs, "type_id"));
            }
        }
    }

    private static Saved nameless(long place) {
        return new Saved("Private Structure #" + place, null, null);
    }

    @Test
    void theOtherCharactersAreAskedForThePlacesTheOwnerMayNotSee() throws SQLException {
        doReturn(new StructureDto("Perimeter - Home", PERIMETER, FORTIZAR)).when(universe)
                .getStructure(HOME, "login of " + ALT);
        doThrow(new LoginExpiredException("Pilot")).when(auth).getValidAccessToken(LOGGED_OUT);
        owns(PILOT, TRITANIUM, HOME, HIDDEN);
        assertEquals(nameless(HOME), saved(HOME));

        service.findNames(List.of(PILOT, LOGGED_OUT, ALT));
        service.findNames(List.of(PILOT, LOGGED_OUT, ALT));

        assertEquals(new Saved("Perimeter - Home", PERIMETER, FORTIZAR), saved(HOME));
        assertEquals(nameless(HIDDEN), saved(HIDDEN));
        verify(universe, times(2)).getStructure(anyLong(), eq("login of " + PILOT));
        verify(universe, times(2)).getStructure(anyLong(), eq("login of " + ALT));
    }

    @Test
    void onlyAFewPlacesAreAskedAboutAtOnce() {
        owns(PILOT, TRITANIUM, LongStream.range(HOME, HOME + 25).toArray());

        service.findNames(List.of(PILOT, ALT));
        verify(universe, times(20)).getStructure(anyLong(), eq("login of " + ALT));

        service.findNames(List.of(PILOT, ALT));
        verify(universe, times(25)).getStructure(anyLong(), eq("login of " + ALT));
    }

    @Test
    void aPlaceNobodyMaySeeIsCalledAfterItsSystemFromThePublicList() throws SQLException {
        long renamed = HIDDEN + 1;
        when(adam4Eve.fetchStructures()).thenReturn(LIST + HOME + ";35833;" + PERIMETER + ";\"Perimeter - Home\";\n"
                + HIDDEN + ";;" + WORMHOLE + ";\"\";\n" + renamed + ";0;" + PERIMETER + ";\"Free <html> Port\";\n");
        owns(PILOT, TRITANIUM, HOME, HIDDEN, renamed);

        service.findNames(List.of(PILOT));

        assertEquals(new Saved("Perimeter - Home", PERIMETER, FORTIZAR), saved(HOME));
        assertEquals(new Saved("J123456 - Private Structure", WORMHOLE, null), saved(HIDDEN));
        assertEquals(new Saved("Perimeter - Private Structure", PERIMETER, null), saved(renamed));
    }

    @Test
    void thePublicListIsOnlyDownloadedForAPlaceWithoutASystem() {
        doReturn(new StructureDto("Perimeter - Home", PERIMETER, FORTIZAR)).when(universe)
                .getStructure(HOME, "login of " + PILOT);
        owns(PILOT, TRITANIUM, HOME);
        service.findNames(List.of(PILOT));
        verifyNoInteractions(adam4Eve);

        owns(PILOT, TRITANIUM, HOME, HIDDEN);
        service.findNames(List.of(PILOT));
        service.findNames(List.of(PILOT));
        verify(adam4Eve, times(1)).fetchStructures();

        owns(PILOT, TRITANIUM, HOME, HIDDEN, HIDDEN + 1);
        service.findNames(List.of(PILOT));
        verify(adam4Eve, times(1)).fetchStructures();
        when(clock.instant()).thenReturn(NOW.plus(Duration.ofDays(2)));
        service.findNames(List.of(PILOT));
        verify(adam4Eve, times(2)).fetchStructures();

        when(clock.instant()).thenReturn(NOW.plus(Duration.ofDays(29)));
        service.findNames(List.of(PILOT));
        verify(adam4Eve, times(2)).fetchStructures();
        when(clock.instant()).thenReturn(NOW.plus(Duration.ofDays(31)));
        service.findNames(List.of(PILOT));
        verify(adam4Eve, times(3)).fetchStructures();
    }

    @Test
    void aListThatCantBeReadIsTriedAgainAnHourLater() throws SQLException {
        String good = LIST + HIDDEN + ";;" + WORMHOLE + ";\"\";\n";
        when(adam4Eve.fetchStructures()).thenThrow(new IllegalStateException("HTTP 503"))
                .thenReturn("<html>Moved</html>").thenReturn(good);
        owns(PILOT, TRITANIUM, HIDDEN);

        service.findNames(List.of(PILOT));
        service.findNames(List.of(PILOT));
        verify(adam4Eve, times(1)).fetchStructures();

        when(clock.instant()).thenReturn(NOW.plus(Duration.ofMinutes(61)));
        service.findNames(List.of(PILOT));
        assertEquals(nameless(HIDDEN), saved(HIDDEN));

        when(clock.instant()).thenReturn(NOW.plus(Duration.ofMinutes(122)));
        service.findNames(List.of(PILOT));
        assertEquals(new Saved("J123456 - Private Structure", WORMHOLE, null), saved(HIDDEN));
    }

    @Test
    void aPlaceWhoseNameIsKnownOnlyGetsItsPictureFromTheList() throws SQLException {
        when(adam4Eve.fetchStructures()).thenReturn(LIST + HOME + ";35833;" + WORMHOLE + ";\"J123456 - Old\";\n");
        locations.upsert(HOME, "Perimeter - Home", "structure", PERIMETER);

        service.findNames(List.of(PILOT));

        assertEquals(new Saved("Perimeter - Home", PERIMETER, FORTIZAR), saved(HOME));
    }

    @Test
    void planetaryGoodsAreInTheOnlySystemTheirOwnerPaysTaxesIn() throws SQLException {
        owns(PILOT, BACTERIA, HOME, HIDDEN);
        paidTaxes(PILOT, "Export Duty for J123456 II", "Export Duty for J123456 VIII (Oris)", "Something else");

        service.findNames(List.of(PILOT));

        assertEquals(new Saved("J123456 - Private Structure", WORMHOLE, null), saved(HOME));
        assertEquals(new Saved("J123456 - Private Structure", WORMHOLE, null), saved(HIDDEN));
        verify(universe, times(1)).resolveSolarSystemId(anyString());
    }

    @Test
    void whereGoodsAreIsNeverGuessed() throws SQLException {
        owns(PILOT, BACTERIA, HOME);
        service.findNames(List.of(PILOT));
        assertEquals(nameless(HOME), saved(HOME), "no taxes");

        paidTaxes(PILOT, "Export Duty for J123456 II", "Export Duty for Perimeter III");
        service.findNames(List.of(PILOT));
        assertEquals(nameless(HOME), saved(HOME), "taxes in two systems");

        owns(ALT, TRITANIUM, HIDDEN);
        paidTaxes(ALT, "Export Duty for J123456 II");
        service.findNames(List.of(PILOT, ALT));
        assertEquals(nameless(HIDDEN), saved(HIDDEN), "minerals don't come from a planet");
    }

    @Test
    void aPlaceTwoCharactersUseIsInTheSystemTheyShare() throws SQLException {
        owns(PILOT, BACTERIA, HOME);
        owns(ALT, BACTERIA, HOME);
        paidTaxes(PILOT, "Export Duty for J123456 II", "Export Duty for Perimeter III");
        paidTaxes(ALT, "Export Duty for J123456 V");

        service.findNames(List.of(PILOT, ALT));

        assertEquals(new Saved("J123456 - Private Structure", WORMHOLE, null), saved(HOME));
    }

    @Test
    void aStructureOfYourCorporationIsFoundAmongItsAssets() throws SQLException {
        owns(PILOT, BACTERIA, HOME);
        new CorporationDao(database).replaceAssets(98000001L, List.of(asset(HOME, CUSTOMS_OFFICE, WORMHOLE)));

        service.findNames(List.of(PILOT));

        assertEquals(new Saved("J123456 - Private Structure", WORMHOLE, CUSTOMS_OFFICE), saved(HOME));
        verifyNoInteractions(adam4Eve);
    }

    @Test
    void nothingIsSavedWhenEveCantNameTheSystem() throws SQLException {
        when(adam4Eve.fetchStructures()).thenReturn(LIST + HOME + ";35833;" + PERIMETER + ";\"Perimeter - Home\";\n");
        doThrow(new EsiException(502, "Bad gateway")).when(universe).resolveNames(anyList());
        owns(PILOT, TRITANIUM, HOME);
        service.findNames(List.of(PILOT));
        assertEquals(nameless(HOME), saved(HOME));

        doReturn(List.of(new UniverseNameDto(PERIMETER, "Perimeter", "solar_system"))).when(universe)
                .resolveNames(anyList());
        when(clock.instant()).thenReturn(NOW.plus(Duration.ofHours(2)));
        service.findNames(List.of(PILOT));
        assertEquals(new Saved("Perimeter - Home", PERIMETER, FORTIZAR), saved(HOME));
    }

    @Test
    void theNameEveGivesReplacesThePrivateOne() throws SQLException {
        when(adam4Eve.fetchStructures()).thenReturn(LIST + HOME + ";;" + PERIMETER + ";\"\";\n");
        owns(PILOT, TRITANIUM, HOME);
        service.findNames(List.of(PILOT));
        assertEquals(new Saved("Perimeter - Private Structure", PERIMETER, null), saved(HOME));

        doReturn(new StructureDto("Perimeter - Home", PERIMETER, FORTIZAR)).when(universe)
                .getStructure(HOME, "login of " + ALT);
        names.resolveLocations(List.of(HOME), ALT, "login of " + ALT);

        assertEquals(new Saved("Perimeter - Home", PERIMETER, FORTIZAR), saved(HOME));
        assertEquals(Optional.of("Perimeter - Home"), locations.findName(HOME, PILOT));
        verify(universe, never()).resolveSolarSystemId(anyString());
    }
}

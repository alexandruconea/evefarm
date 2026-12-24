package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class LocationCacheDaoTest {

    private static final long JITA_4_4 = 60003760L;
    private static final long CITADEL = 1051964920941L;
    private static final long GONE = 1051964920942L;
    private static final long KEEPSTAR = 35834L;
    private static final long PILOT = 2124165849L;
    private static final long ALT = 2124165850L;

    private Database database;
    private LocationCacheDao locations;
    private CharacterDao characters;

    @BeforeEach
    void setUp() {
        database = new Database(":memory:");
        MigrationRunner.run(database);
        locations = new LocationCacheDao(database);
        characters = new CharacterDao(database);
        characters.upsert(PILOT, "Malpais Legate", List.of(), "owner");
        characters.upsert(ALT, "Alt One", List.of(), "owner");
    }

    private void savedAgo(long locationId, Duration age) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "UPDATE location_cache SET cached_at = ? WHERE location_id = ?")) {
            ps.setString(1, Instant.now().minus(age).toString());
            ps.setLong(2, locationId);
            ps.executeUpdate();
        }
    }

    private void savedBeforeTypesWereRead(long locationId) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "UPDATE location_cache SET cached_at = '' WHERE location_id = ?")) {
            ps.setLong(1, locationId);
            ps.executeUpdate();
        }
    }

    private void refusedAgo(long characterId, Duration age) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "UPDATE location_refusal SET refused_at = ? WHERE character_id = ?")) {
            ps.setString(1, Instant.now().minus(age).toString());
            ps.setLong(2, characterId);
            ps.executeUpdate();
        }
    }

    @Test
    void anUnknownLocationIsAskedForAgainAfterADay() throws SQLException {
        locations.saveUnknown(CITADEL, "Unknown Structure #" + CITADEL);
        assertEquals(Optional.of("Unknown Structure #" + CITADEL), locations.findName(CITADEL, PILOT));
        assertEquals(Set.of(CITADEL), locations.findExistingIds(List.of(CITADEL), PILOT));

        savedAgo(CITADEL, Duration.ofDays(2));

        assertEquals(Optional.empty(), locations.findName(CITADEL, PILOT));
        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), PILOT));
    }

    @Test
    void aRefusedStructureIsAskedForWithOtherCharactersAndAgainAfterADay() throws SQLException {
        locations.saveRefused(CITADEL, PILOT, "Unknown Structure #" + CITADEL);

        assertEquals(Set.of(CITADEL), locations.findExistingIds(List.of(CITADEL, JITA_4_4), PILOT));
        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), ALT));
        assertEquals(Optional.empty(), locations.findName(CITADEL, ALT));

        locations.saveRefused(CITADEL, ALT, "Unknown Structure #" + CITADEL);
        refusedAgo(PILOT, Duration.ofDays(2));

        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), PILOT));
        assertEquals(Set.of(CITADEL), locations.findExistingIds(List.of(CITADEL), ALT));

        characters.remove(ALT);
        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), ALT), "it may be added again");
    }

    @Test
    void aRefusalNeverReplacesANameButReplacesAnUnknownLocation() throws SQLException {
        locations.upsert(CITADEL, "Keepstar", "structure", 30000142L);
        locations.saveRefused(CITADEL, PILOT, "Unknown Structure #" + CITADEL);
        assertEquals(Optional.of("Keepstar"), locations.findName(CITADEL, ALT));

        locations.saveUnknown(GONE, "Unknown Structure #" + GONE);
        savedAgo(GONE, Duration.ofDays(2));
        locations.saveRefused(GONE, PILOT, "Unknown Structure #" + GONE);

        assertEquals(Set.of(GONE), locations.findExistingIds(List.of(GONE), PILOT));
        assertEquals(Set.of(), locations.findExistingIds(List.of(GONE), ALT));
    }

    @Test
    void aStructureThatIsGoneKeepsTheNameItHad() {
        locations.upsert(CITADEL, "Keepstar", "structure", 30000142L, KEEPSTAR);

        locations.saveUnknown(CITADEL, "Unknown Structure #" + CITADEL);

        assertEquals(Optional.of("Keepstar"), locations.findName(CITADEL, PILOT));
    }

    @Test
    void aStructureNobodyMayDockAtAnyMoreIsUnknownOnceItIsGone() throws SQLException {
        locations.saveRefused(CITADEL, PILOT, "Unknown Structure #" + CITADEL);

        locations.saveUnknown(CITADEL, "Unknown Structure #" + CITADEL);

        assertEquals(Set.of(CITADEL), locations.findExistingIds(List.of(CITADEL), ALT), "no need to ask as another");
        savedAgo(CITADEL, Duration.ofDays(2));
        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), ALT));
    }

    @Test
    void aPlaceSavedBeforeItsTypeWasReadIsAskedForOnceMore() throws SQLException {
        locations.upsert(CITADEL, "Keepstar", "structure", 30000142L);
        savedBeforeTypesWereRead(CITADEL);
        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), PILOT));

        locations.saveRefused(CITADEL, PILOT, "Unknown Structure #" + CITADEL);
        assertEquals(Optional.of("Keepstar"), locations.findName(CITADEL, PILOT), "not asked again the same day");
        assertEquals(Set.of(), locations.findExistingIds(List.of(CITADEL), ALT), "but the others may still dock");

        locations.upsert(CITADEL, "Keepstar", "structure", 30000142L, KEEPSTAR);
        assertEquals(Set.of(CITADEL), locations.findExistingIds(List.of(CITADEL), ALT));
    }

    @Test
    void aPlaceSavedBeforeItsTypeWasReadIsNotAskedForForeverWhenItIsGone() throws SQLException {
        locations.upsert(CITADEL, "Keepstar", "structure", 30000142L);
        savedBeforeTypesWereRead(CITADEL);

        locations.saveUnknown(CITADEL, "Unknown Structure #" + CITADEL);

        assertEquals(Optional.of("Keepstar"), locations.findName(CITADEL, ALT));
    }

    @Test
    void aKnownLocationStaysCached() throws SQLException {
        locations.upsert(JITA_4_4, "Jita IV - Moon 4 - Caldari Navy Assembly Plant", "station", 30000142L);

        savedAgo(JITA_4_4, Duration.ofDays(400));

        assertEquals(Optional.of("Jita IV - Moon 4 - Caldari Navy Assembly Plant"),
                locations.findName(JITA_4_4, PILOT));
        assertEquals(Set.of(JITA_4_4), locations.findExistingIds(List.of(JITA_4_4), PILOT));
    }
}

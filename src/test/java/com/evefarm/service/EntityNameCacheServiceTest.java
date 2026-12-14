package com.evefarm.service;

import com.evefarm.db.Database;
import com.evefarm.db.MigrationRunner;
import com.evefarm.db.dao.EntityNameCacheDao;
import com.evefarm.esi.EsiException;
import com.evefarm.esi.UniverseApi;
import com.evefarm.esi.dto.UniverseNameDto;
import org.junit.jupiter.api.Test;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class EntityNameCacheServiceTest {

    private static final long MALPAIS = 2124165849L;
    private static final long CALDARI_NAVY = 1000035L;
    private static final long SYNDICATE = 1000147L;
    private static final long NOT_AN_ENTITY = 1051964920941L;

    @Test
    void anIdEveCantNameDoesntCostTheOthersTheirNames() {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        UniverseApi universe = mock(UniverseApi.class);
        when(universe.resolveNames(anyList())).thenAnswer(call -> {
            List<Long> ids = call.getArgument(0);
            if (ids.contains(NOT_AN_ENTITY)) {
                throw new EsiException(404, "{\"error\":\"Ensure all IDs are valid before resolving\"}");
            }
            return ids.stream().map(id -> new UniverseNameDto(id, id == MALPAIS ? "Malpais Legate" : "Caldari Navy",
                    id == MALPAIS ? "character" : "corporation")).toList();
        });
        EntityNameCacheService names = new EntityNameCacheService(universe, new EntityNameCacheDao(database));

        Map<Long, String> resolved = names.resolveEntityNames(List.of(MALPAIS, NOT_AN_ENTITY, CALDARI_NAVY));

        assertEquals(Map.of(MALPAIS, "Malpais Legate", CALDARI_NAVY, "Caldari Navy",
                NOT_AN_ENTITY, "#" + NOT_AN_ENTITY), resolved);
    }

    @Test
    void aCorporationEveRenamedGetsItsNewNameAfterAWeek() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        EntityNameCacheDao dao = new EntityNameCacheDao(database);
        dao.upsert(SYNDICATE, "Intaki Syndicate", "corporation");
        UniverseApi universe = mock(UniverseApi.class);
        when(universe.resolveNames(List.of(SYNDICATE)))
                .thenReturn(List.of(new UniverseNameDto(SYNDICATE, "State Syndicate", "corporation")));
        EntityNameCacheService names = new EntityNameCacheService(universe, dao);

        assertEquals(Map.of(SYNDICATE, "Intaki Syndicate"), names.resolveEntityNames(List.of(SYNDICATE)));
        verify(universe, never()).resolveNames(anyList());

        checkedDaysAgo(database, 8);
        assertEquals(Map.of(SYNDICATE, "State Syndicate"), names.resolveEntityNames(List.of(SYNDICATE)));
        names.resolveEntityNames(List.of(SYNDICATE));
        verify(universe, times(1)).resolveNames(anyList());
    }

    @Test
    void aSavedNameStaysWhenEveCantNameItAnymoreOrIsDown() throws SQLException {
        Database database = new Database(":memory:");
        MigrationRunner.run(database);
        EntityNameCacheDao dao = new EntityNameCacheDao(database);
        dao.upsert(MALPAIS, "Malpais Legate", "character");
        checkedDaysAgo(database, 8);
        UniverseApi universe = mock(UniverseApi.class);
        when(universe.resolveNames(List.of(MALPAIS))).thenThrow(new EsiException(503, "down"))
                .thenThrow(new EsiException(404, "not found"));
        EntityNameCacheService names = new EntityNameCacheService(universe, dao);

        assertEquals(Map.of(MALPAIS, "Malpais Legate"), names.resolveEntityNames(List.of(MALPAIS)));
        assertEquals(Map.of(MALPAIS, "Malpais Legate"), names.resolveEntityNames(List.of(MALPAIS)));
        names.resolveEntityNames(List.of(MALPAIS));

        verify(universe, times(2)).resolveNames(anyList());
    }

    private static void checkedDaysAgo(Database database, int days) throws SQLException {
        try (PreparedStatement ps = database.connection().prepareStatement(
                "UPDATE entity_name_cache SET cached_at = ?")) {
            ps.setString(1, Instant.now().minus(Duration.ofDays(days)).toString());
            ps.executeUpdate();
        }
    }
}

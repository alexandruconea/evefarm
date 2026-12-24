package com.evefarm.esi;

import com.evefarm.model.Incursion;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StarMapApiTest {

    private static final Duration AGE = Duration.ofMinutes(4);
    private static final Duration FRESH_FOR = Duration.ofMinutes(56);

    private final EsiHttpClient client = mock(EsiHttpClient.class);
    private final StarMapApi api = new StarMapApi(client);

    private void answer(String path, String json) throws Exception {
        when(client.getCached(path, null, Map.of())).thenReturn(new EsiHttpClient.Cached(json, AGE, FRESH_FOR));
        when(client.readTree(eq(json), anyString())).thenReturn(new ObjectMapper().readTree(json));
    }

    @Test
    void killsAndJumpsAreReadForEachSystemWithTheirAge() throws Exception {
        answer("/universe/system_kills/", """
                [{"npc_kills": 226, "pod_kills": 2, "ship_kills": 5, "system_id": 30004111}]""");
        answer("/universe/system_jumps/", """
                [{"ship_jumps": 15, "system_id": 30004285}, {"ship_jumps": 2547, "system_id": 30000142}]""");

        assertEquals(new StarMapApi.Reading<>(Map.of(30_004_111L, new SystemKills(5, 2, 226)), AGE, FRESH_FOR),
                api.kills());
        assertEquals(Map.of(30_004_285L, 15, 30_000_142L, 2_547), api.jumps().value());
    }

    @Test
    void aSystemIsHeldByAnAllianceByAFactionOrByNobody() throws Exception {
        answer("/sovereignty/systems", """
                {"solar_systems": [
                  {"solar_system_id": 30000001, "claim": {"faction": {"faction_id": 500007}}},
                  {"solar_system_id": 30000208, "claim": {"alliance": {"alliance_id": 99003581,
                    "corporation_id": 98599770, "claimed_since": "2020-10-08T00:38:16Z",
                    "sovereignty_hub": {"id": 1034510825648, "vulnerability_window":
                      {"start": "2026-12-24T09:30:00Z", "end": "2026-12-24T12:30:00Z"}},
                    "is_capital_system": false, "development": {"activity_defense_multiplier": 6.0,
                      "military_level": 5, "industrial_level": 5, "strategic_level": 5}}}},
                  {"solar_system_id": 30000209, "claim": {"alliance": {"alliance_id": 99003581}}},
                  {"solar_system_id": 30000326, "claim": {"unclaimed": true}}]}""");

        assertEquals(Map.of(30_000_001L, SystemHolder.faction(500_007),
                30_000_208L, new SystemHolder(99_003_581, 6.0, Instant.parse("2026-12-24T09:30:00Z"),
                        Instant.parse("2026-12-24T12:30:00Z")),
                30_000_209L, new SystemHolder(99_003_581, null, null, null)), api.holders().value());
    }

    @Test
    void incursionsAreReadWithTheirSystems() throws Exception {
        answer("/incursions/", """
                [{"constellation_id": 20000017, "faction_id": 500019, "has_boss": true, "influence": 0.25,
                  "infested_solar_systems": [30000119, 30000120], "staging_solar_system_id": 30000119,
                  "state": "established", "type": "Incursion"}]""");

        assertEquals(List.of(new Incursion("established", 0.25, true, 30_000_119, List.of(30_000_119L, 30_000_120L))),
                api.incursions().value());
    }

    @Test
    void howContestedASystemIsComesFromItsVictoryPoints() throws Exception {
        answer("/fw/systems/", """
                [{"contested": "contested", "occupier_faction_id": 500003, "owner_faction_id": 500002,
                  "solar_system_id": 1, "victory_points": 15000, "victory_points_threshold": 75000},
                 {"contested": "vulnerable", "occupier_faction_id": 500001, "owner_faction_id": 500001,
                  "solar_system_id": 2, "victory_points": 80000, "victory_points_threshold": 75000},
                 {"contested": "uncontested", "occupier_faction_id": 500004, "owner_faction_id": 500004,
                  "solar_system_id": 3, "victory_points": 0, "victory_points_threshold": 0}]""");

        assertEquals(Map.of(1L, new WarfareSystem(500_003, 0.2), 2L, new WarfareSystem(500_001, 1),
                3L, new WarfareSystem(500_004, 0)), api.warfare().value());
    }
}

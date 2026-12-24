package com.evefarm.esi;

import com.evefarm.model.Incursion;
import com.evefarm.model.SystemHolder;
import com.evefarm.model.SystemKills;
import com.evefarm.model.WarfareSystem;
import com.evefarm.util.DateUtil;
import com.fasterxml.jackson.databind.JsonNode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

public final class StarMapApi {

    private static final String RESPONSE = "ESI star map response";

    public record Reading<T>(T value, Duration age, Duration freshFor) {
    }

    private final EsiHttpClient client;

    public StarMapApi(EsiHttpClient client) {
        this.client = client;
    }

    public Reading<Map<Long, SystemKills>> kills() {
        return read("/universe/system_kills/", answer -> {
            Map<Long, SystemKills> kills = new HashMap<>();
            answer.forEach(system -> kills.put(system.path("system_id").asLong(),
                    new SystemKills(system.path("ship_kills").asInt(), system.path("pod_kills").asInt(),
                            system.path("npc_kills").asInt())));
            return kills;
        });
    }

    public Reading<Map<Long, Integer>> jumps() {
        return read("/universe/system_jumps/", answer -> {
            Map<Long, Integer> jumps = new HashMap<>();
            answer.forEach(system -> jumps.put(system.path("system_id").asLong(),
                    system.path("ship_jumps").asInt()));
            return jumps;
        });
    }

    public Reading<Map<Long, SystemHolder>> holders() {
        return read("/sovereignty/systems", answer -> {
            Map<Long, SystemHolder> holders = new HashMap<>();
            for (JsonNode system : answer.path("solar_systems")) {
                SystemHolder holder = holder(system.path("claim"));
                if (holder != null) {
                    holders.put(system.path("solar_system_id").asLong(), holder);
                }
            }
            return holders;
        });
    }

    private static SystemHolder holder(JsonNode claim) {
        JsonNode alliance = claim.path("alliance");
        if (alliance.has("alliance_id")) {
            JsonNode window = alliance.path("sovereignty_hub").path("vulnerability_window");
            JsonNode defense = alliance.path("development").path("activity_defense_multiplier");
            return new SystemHolder(alliance.path("alliance_id").asLong(),
                    defense.isNumber() ? defense.asDouble() : null,
                    DateUtil.parseInstant(window.path("start").asText()).orElse(null),
                    DateUtil.parseInstant(window.path("end").asText()).orElse(null));
        }
        JsonNode faction = claim.path("faction").path("faction_id");
        return faction.isNumber() ? SystemHolder.faction(faction.asLong()) : null;
    }

    public Reading<List<Incursion>> incursions() {
        return read("/incursions/", answer -> {
            List<Incursion> incursions = new ArrayList<>();
            for (JsonNode incursion : answer) {
                List<Long> systems = new ArrayList<>();
                incursion.path("infested_solar_systems").forEach(system -> systems.add(system.asLong()));
                incursions.add(new Incursion(incursion.path("state").asText(), incursion.path("influence").asDouble(),
                        incursion.path("has_boss").asBoolean(), incursion.path("staging_solar_system_id").asLong(),
                        List.copyOf(systems)));
            }
            return incursions;
        });
    }

    public Reading<Map<Long, WarfareSystem>> warfare() {
        return read("/fw/systems/", answer -> {
            Map<Long, WarfareSystem> systems = new HashMap<>();
            for (JsonNode system : answer) {
                double threshold = system.path("victory_points_threshold").asDouble();
                systems.put(system.path("solar_system_id").asLong(), new WarfareSystem(
                        system.path("occupier_faction_id").asLong(),
                        threshold <= 0 ? 0 : Math.min(1, system.path("victory_points").asDouble() / threshold)));
            }
            return systems;
        });
    }

    private <T> Reading<T> read(String path, Function<JsonNode, T> parser) {
        EsiHttpClient.Cached answer = client.getCached(path, null, Map.of());
        return new Reading<>(parser.apply(client.readTree(answer.body(), RESPONSE)), answer.age(),
                answer.freshFor());
    }
}

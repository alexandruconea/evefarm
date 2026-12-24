package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.JdbcUtil;
import com.evefarm.model.StarMap;
import com.evefarm.model.StarSystem;
import com.evefarm.model.StationService;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class StarMapDao {

    private static final List<String> TABLES = List.of("sde_map_system", "sde_map_gate", "sde_map_station");

    public record Owned(long locationId, long systemId, double value) {
    }

    private interface Row<T> {
        T read(ResultSet rs) throws SQLException;
    }

    private final Database database;

    public StarMapDao(Database database) {
        this.database = database;
    }

    public void replaceAll(List<StarSystem> systems, List<StarMap.Gate> gates, List<StarMap.Station> stations) {
        database.transaction("Failed to save the star map", connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String table : TABLES) {
                    statement.executeUpdate("DELETE FROM " + table);
                }
            }
            insertSystems(connection, systems);
            try (PreparedStatement ps = connection.prepareStatement(
                    "INSERT OR IGNORE INTO sde_map_gate(from_system_id, to_system_id) VALUES (?, ?)")) {
                for (StarMap.Gate gate : gates) {
                    ps.setLong(1, gate.from());
                    ps.setLong(2, gate.to());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
            insertStations(connection, stations);
        });
    }

    private static void insertStations(Connection connection, List<StarMap.Station> stations) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT OR REPLACE INTO sde_map_station(station_id, system_id, name, type_id, corporation_id,
                                                       corporation_name, faction_id, faction_name, services)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            for (StarMap.Station station : stations) {
                StarMap.Owner owner = station.owner();
                ps.setLong(1, station.id());
                ps.setLong(2, station.systemId());
                ps.setString(3, station.name());
                JdbcUtil.setNullable(ps, 4, station.typeId());
                JdbcUtil.setNullable(ps, 5, owner == null ? null : (Long) owner.corporationId());
                ps.setString(6, owner == null ? null : owner.corporation());
                JdbcUtil.setNullable(ps, 7, owner == null ? null : owner.factionId());
                ps.setString(8, owner == null ? null : owner.faction());
                ps.setString(9, station.services().stream().sorted().map(Enum::name)
                        .collect(Collectors.joining(",")));
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    private static void insertSystems(Connection connection, List<StarSystem> systems) throws SQLException {
        try (PreparedStatement ps = connection.prepareStatement("""
                INSERT OR REPLACE INTO sde_map_system(system_id, name, security, constellation_id,
                                                      constellation_name, region_id, region_name, map_x, map_y,
                                                      x, y, z)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            for (StarSystem system : systems) {
                ps.setLong(1, system.id());
                ps.setString(2, system.name());
                ps.setDouble(3, system.security());
                ps.setLong(4, system.constellationId());
                ps.setString(5, system.constellation());
                ps.setLong(6, system.regionId());
                ps.setString(7, system.region());
                ps.setDouble(8, system.mapX());
                ps.setDouble(9, system.mapY());
                ps.setDouble(10, system.x());
                ps.setDouble(11, system.y());
                ps.setDouble(12, system.z());
                ps.addBatch();
            }
            ps.executeBatch();
        }
    }

    public StarMap load() {
        return new StarMap(
                list("SELECT * FROM sde_map_system ORDER BY system_id", rs -> new StarSystem(rs.getLong("system_id"),
                        rs.getString("name"), rs.getDouble("security"), rs.getLong("constellation_id"),
                        rs.getString("constellation_name"), rs.getLong("region_id"), rs.getString("region_name"),
                        rs.getDouble("map_x"), rs.getDouble("map_y"), rs.getDouble("x"), rs.getDouble("y"),
                        rs.getDouble("z"))),
                list("SELECT from_system_id, to_system_id FROM sde_map_gate",
                        rs -> new StarMap.Gate(rs.getLong(1), rs.getLong(2))),
                loadStations());
    }

    private List<StarMap.Station> loadStations() {
        Map<Long, StarMap.Owner> owners = new HashMap<>();
        Map<String, Set<StationService>> services = new HashMap<>();
        return list("SELECT * FROM sde_map_station ORDER BY station_id", rs -> {
            Long corporation = JdbcUtil.getNullableLong(rs, "corporation_id");
            if (corporation != null && !owners.containsKey(corporation)) {
                owners.put(corporation, new StarMap.Owner(corporation, rs.getString("corporation_name"),
                        JdbcUtil.getNullableLong(rs, "faction_id"), rs.getString("faction_name")));
            }
            return new StarMap.Station(rs.getLong("station_id"), rs.getLong("system_id"), rs.getString("name"),
                    JdbcUtil.getNullableLong(rs, "type_id"), owners.get(corporation),
                    services.computeIfAbsent(rs.getString("services"), StarMapDao::services));
        });
    }

    private static Set<StationService> services(String saved) {
        List<String> names = List.of(saved.split(","));
        return Arrays.stream(StationService.values()).filter(service -> names.contains(service.name()))
                .collect(Collectors.toUnmodifiableSet());
    }

    public List<Owned> assetValues() {
        return list("""
                SELECT l.location_id, l.system_id, SUM(owned.total_value)
                FROM (SELECT a.location_id, a.total_value
                      FROM asset_current a
                      JOIN characters c ON c.character_id = a.character_id
                      WHERE c.removed_at IS NULL
                      UNION ALL
                      SELECT a.location_id, a.total_value
                      FROM corporation_asset a
                      JOIN corporation co ON co.corporation_id = a.corporation_id) owned
                JOIN location_cache l ON l.location_id = owned.location_id
                WHERE l.system_id IS NOT NULL
                GROUP BY l.location_id
                """, rs -> new Owned(rs.getLong(1), rs.getLong(2), rs.getDouble(3)));
    }

    public Map<String, Integer> npcKillsBySystem() {
        Map<String, Integer> kills = new HashMap<>();
        list("""
                SELECT k.solar_system, COUNT(*)
                FROM character_kills k
                JOIN characters c ON c.character_id = k.character_id
                WHERE c.removed_at IS NULL AND k.solar_system IS NOT NULL
                GROUP BY k.solar_system
                """, rs -> kills.put(rs.getString(1), rs.getInt(2)));
        return kills;
    }

    private <T> List<T> list(String sql, Row<T> row) {
        synchronized (database) {
            try (Statement statement = database.connection().createStatement();
                 ResultSet rs = statement.executeQuery(sql)) {
                List<T> rows = new ArrayList<>();
                while (rs.next()) {
                    rows.add(row.read(rs));
                }
                return rows;
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read the star map", e);
            }
        }
    }
}

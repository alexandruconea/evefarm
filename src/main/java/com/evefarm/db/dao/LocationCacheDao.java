package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.JdbcUtil;
import com.evefarm.util.Chunks;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class LocationCacheDao {

    public record FoundPlace(long locationId, String name, long systemId, Long typeId) {
    }

    public record UsedPlace(long locationId, long characterId) {
    }

    static final Duration UNKNOWN_RETRY = Duration.ofDays(1);
    private static final String STILL_VALID = """
             AND CASE
               WHEN location_type = 'unknown' THEN cached_at >= ?
               WHEN location_type = 'refused' OR cached_at = '' THEN EXISTS (
                 SELECT 1 FROM location_refusal r
                 WHERE r.location_id = location_cache.location_id AND r.character_id = ? AND r.refused_at >= ?)
               ELSE 1
             END
            """;

    private final Database database;

    public LocationCacheDao(Database database) {
        this.database = database;
    }

    private static void bindStillValid(PreparedStatement ps, int index, long characterId) throws SQLException {
        String retryAfter = Instant.now().minus(UNKNOWN_RETRY).toString();
        ps.setString(index, retryAfter);
        ps.setLong(index + 1, characterId);
        ps.setString(index + 2, retryAfter);
    }

    public Optional<String> findName(long locationId, long characterId) {
        String sql = "SELECT name FROM location_cache WHERE location_id = ?" + STILL_VALID;
        synchronized (database) {
            Connection connection = database.connection();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, locationId);
                bindStillValid(ps, 2, characterId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        return Optional.ofNullable(rs.getString("name"));
                    }
                    return Optional.empty();
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read location_cache for " + locationId, e);
            }
        }
    }

    public Set<Long> findExistingIds(Collection<Long> locationIds, long characterId) {
        List<Long> distinct = locationIds.stream().distinct().toList();
        Set<Long> result = new HashSet<>();
        int chunkSize = 500;
        synchronized (database) {
            Connection connection = database.connection();
            for (List<Long> chunk : Chunks.of(distinct, chunkSize)) {
                String placeholders = JdbcUtil.placeholders(chunk.size());
                String sql = "SELECT location_id FROM location_cache WHERE location_id IN (" + placeholders + ")"
                        + STILL_VALID;
                try (PreparedStatement ps = connection.prepareStatement(sql)) {
                    int index = 1;
                    for (Long id : chunk) {
                        ps.setLong(index++, id);
                    }
                    bindStillValid(ps, index, characterId);
                    try (ResultSet rs = ps.executeQuery()) {
                        while (rs.next()) {
                            result.add(rs.getLong("location_id"));
                        }
                    }
                } catch (SQLException e) {
                    throw new IllegalStateException("Failed to check cached location ids", e);
                }
            }
        }
        return result;
    }

    public void upsert(long locationId, String name, String locationType, Long systemId) {
        upsert(locationId, name, locationType, systemId, null);
    }

    public void upsert(long locationId, String name, String locationType, Long systemId, Long typeId) {
        String sql = """
                INSERT INTO location_cache(location_id, name, location_type, system_id, type_id, cached_at)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(location_id) DO UPDATE SET
                  name = excluded.name,
                  location_type = excluded.location_type,
                  system_id = excluded.system_id,
                  type_id = excluded.type_id,
                  cached_at = excluded.cached_at
                """;
        synchronized (database) {
            Connection connection = database.connection();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                ps.setLong(1, locationId);
                ps.setString(2, name);
                ps.setString(3, locationType);
                JdbcUtil.setNullable(ps, 4, systemId);
                JdbcUtil.setNullable(ps, 5, typeId);
                ps.setString(6, Instant.now().toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to upsert location_cache for " + locationId, e);
            }
        }
    }

    public void saveUnknown(long locationId, String name) {
        String sql = """
                INSERT INTO location_cache(location_id, name, location_type, cached_at)
                VALUES (?, ?, 'unknown', ?)
                ON CONFLICT(location_id) DO UPDATE SET
                  location_type = CASE location_type WHEN 'refused' THEN 'unknown' ELSE location_type END,
                  cached_at = excluded.cached_at
                """;
        synchronized (database) {
            try (PreparedStatement ps = database.connection().prepareStatement(sql)) {
                ps.setLong(1, locationId);
                ps.setString(2, name);
                ps.setString(3, Instant.now().toString());
                ps.executeUpdate();
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to save the unknown location " + locationId, e);
            }
        }
    }

    public void saveRefused(long locationId, long characterId, String name) {
        String now = Instant.now().toString();
        database.transaction("Failed to save the refused location " + locationId, connection -> {
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO location_cache(location_id, name, location_type, system_id, cached_at)
                    VALUES (?, ?, 'refused', NULL, ?)
                    ON CONFLICT(location_id) DO UPDATE SET
                      location_type = excluded.location_type,
                      cached_at = excluded.cached_at
                    WHERE location_cache.location_type = 'unknown'
                    """)) {
                ps.setLong(1, locationId);
                ps.setString(2, name);
                ps.setString(3, now);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = connection.prepareStatement("""
                    INSERT INTO location_refusal(location_id, character_id, refused_at) VALUES (?, ?, ?)
                    ON CONFLICT(location_id, character_id) DO UPDATE SET refused_at = excluded.refused_at
                    """)) {
                ps.setLong(1, locationId);
                ps.setLong(2, characterId);
                ps.setString(3, now);
                ps.executeUpdate();
            }
        });
    }

    public List<Long> placesToAskAbout(long characterId, Instant refusedBefore, int most) {
        return Queries.list(database, """
                SELECT location_id FROM location_cache
                WHERE (location_type = 'refused' OR location_type = 'structure' AND cached_at = '')
                  AND location_id IN (SELECT location_id FROM asset_current
                                      UNION SELECT location_id FROM corporation_asset)
                  AND NOT EXISTS (SELECT 1 FROM location_refusal r WHERE r.location_id = location_cache.location_id
                                  AND r.character_id = ? AND r.refused_at >= ?)
                LIMIT ?
                """, "the places character " + characterId + " wasn't asked about", ps -> {
                    ps.setLong(1, characterId);
                    ps.setString(2, refusedBefore.toString());
                    ps.setInt(3, most);
                }, rs -> rs.getLong(1));
    }

    public List<FoundPlace> placesInCorporationAssets() {
        return Queries.list(database, """
                SELECT l.location_id, a.name, a.location_id AS system_id, a.type_id
                FROM location_cache l
                JOIN corporation_asset a ON a.item_id = l.location_id
                WHERE (l.system_id IS NULL OR l.type_id IS NULL)
                  AND a.location_id >= 30000000 AND a.location_id < 33000000
                """, "the structures of the corporations", ps -> {
                }, rs -> new FoundPlace(rs.getLong("location_id"), rs.getString("name"), rs.getLong("system_id"),
                        rs.getLong("type_id")));
    }

    public Set<Long> placesToLookUp(Instant lookedUpBefore, Instant lastLookUpBefore) {
        return new HashSet<>(Queries.list(database, """
                SELECT location_id FROM location_cache
                WHERE location_id >= 1000000000000 AND (system_id IS NULL OR type_id IS NULL)
                  AND (looked_up_at IS NULL OR looked_up_at < ?)
                  AND NOT EXISTS (SELECT 1 FROM location_cache WHERE looked_up_at >= ?)
                """, "the places to look up", ps -> {
                    ps.setString(1, lookedUpBefore.toString());
                    ps.setString(2, lastLookUpBefore.toString());
                }, rs -> rs.getLong(1)));
    }

    public List<UsedPlace> placesWithOnlyPlanetaryGoods() {
        return Queries.list(database, """
                WITH place AS (
                  SELECT a.location_id FROM asset_current a
                  JOIN location_cache l ON l.location_id = a.location_id
                  LEFT JOIN type_cache t ON t.type_id = a.type_id
                  WHERE l.system_id IS NULL AND l.location_type IN ('refused', 'unknown')
                  GROUP BY a.location_id
                  HAVING MIN(COALESCE(t.category_name, '') IN ('Planetary Resources', 'Planetary Commodities')) = 1)
                SELECT DISTINCT a.location_id, a.character_id
                FROM asset_current a
                JOIN place ON place.location_id = a.location_id
                """, "the places with planetary goods", ps -> {
                }, rs -> new UsedPlace(rs.getLong("location_id"), rs.getLong("character_id")));
    }

    public void saveFound(List<FoundPlace> found) {
        String now = Instant.now().toString();
        database.transaction("Failed to save where some places are", connection -> {
            try (PreparedStatement unnamed = connection.prepareStatement("""
                    UPDATE location_cache SET name = ?, system_id = ?, type_id = COALESCE(?, type_id)
                    WHERE location_id = ? AND location_type IN ('refused', 'unknown')
                    """);
                 PreparedStatement named = connection.prepareStatement("""
                    UPDATE location_cache SET type_id = ?, cached_at = ?
                    WHERE location_id = ? AND location_type = 'structure' AND type_id IS NULL
                    """)) {
                for (FoundPlace place : found) {
                    unnamed.setString(1, place.name());
                    unnamed.setLong(2, place.systemId());
                    JdbcUtil.setNullable(unnamed, 3, place.typeId());
                    unnamed.setLong(4, place.locationId());
                    unnamed.addBatch();
                    if (place.typeId() != null) {
                        named.setLong(1, place.typeId());
                        named.setString(2, now);
                        named.setLong(3, place.locationId());
                        named.addBatch();
                    }
                }
                unnamed.executeBatch();
                named.executeBatch();
            }
        });
    }

    public void saveLookedUp(Collection<Long> locationIds, Instant at) {
        database.transaction("Failed to save which places were looked up", connection -> {
            try (PreparedStatement ps = connection.prepareStatement(
                    "UPDATE location_cache SET looked_up_at = ? WHERE location_id = ?")) {
                for (long locationId : locationIds) {
                    ps.setString(1, at.toString());
                    ps.setLong(2, locationId);
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        });
    }
}

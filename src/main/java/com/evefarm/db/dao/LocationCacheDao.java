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
                      name = excluded.name,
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
}

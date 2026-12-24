package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.JdbcUtil;
import com.evefarm.model.AgentRow;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public final class AgentDao {

    private final Database database;

    public AgentDao(Database database) {
        this.database = database;
    }

    public void replaceAll(List<AgentRow> agents) {
        String insertSql = """
                INSERT INTO sde_agent(
                  agent_id, agent_name, corporation_id, corporation_name, faction_id, faction_name,
                  division_name, agent_type_name, level, is_locator, station_id, station_name,
                  solar_system_name, security, constellation_name, region_name,
                  solar_system_id, constellation_id, region_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        database.transaction("Failed to replace the agent catalog", connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute("DELETE FROM sde_agent");
            }
            try (PreparedStatement ps = connection.prepareStatement(insertSql)) {
                for (AgentRow agent : agents) {
                    ps.setLong(1, agent.agentId());
                    ps.setString(2, agent.agentName());
                    JdbcUtil.setNullable(ps, 3, agent.corporationId());
                    ps.setString(4, agent.corporationName());
                    JdbcUtil.setNullable(ps, 5, agent.factionId());
                    ps.setString(6, agent.factionName());
                    ps.setString(7, agent.divisionName());
                    ps.setString(8, agent.agentTypeName());
                    ps.setInt(9, agent.level());
                    ps.setInt(10, agent.isLocator() ? 1 : 0);
                    JdbcUtil.setNullable(ps, 11, agent.stationId());
                    ps.setString(12, agent.stationName());
                    ps.setString(13, agent.solarSystemName());
                    JdbcUtil.setNullable(ps, 14, agent.security());
                    ps.setString(15, agent.constellationName());
                    ps.setString(16, agent.regionName());
                    JdbcUtil.setNullable(ps, 17, agent.solarSystemId());
                    JdbcUtil.setNullable(ps, 18, agent.constellationId());
                    JdbcUtil.setNullable(ps, 19, agent.regionId());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        });
    }

    public boolean isEmpty() {
        synchronized (database) {
            try (PreparedStatement ps = database.connection().prepareStatement("SELECT 1 FROM sde_agent LIMIT 1");
                 ResultSet rs = ps.executeQuery()) {
                return !rs.next();
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to check the agent catalog", e);
            }
        }
    }

    public boolean hasAgentsWithoutLocationIds() {
        String sql = "SELECT 1 FROM sde_agent WHERE solar_system_id IS NULL AND solar_system_name IS NOT NULL LIMIT 1";
        synchronized (database) {
            try (PreparedStatement ps = database.connection().prepareStatement(sql);
                 ResultSet rs = ps.executeQuery()) {
                return rs.next();
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to check the agent catalog", e);
            }
        }
    }

    public List<AgentRow> listAll() {
        return list("ORDER BY agent_name", List.of());
    }

    public List<AgentRow> atStations(Collection<Long> stationIds) {
        return list("WHERE station_id IN (" + JdbcUtil.placeholders(stationIds.size())
                + ") ORDER BY level DESC, division_name, agent_name", stationIds);
    }

    public Optional<AgentRow> find(long agentId) {
        return list("WHERE agent_id = ?", List.of(agentId)).stream().findFirst();
    }

    private List<AgentRow> list(String which, Collection<Long> parameters) {
        String sql = """
                SELECT agent_id, agent_name, corporation_id, corporation_name, faction_id, faction_name,
                       division_name, agent_type_name, level, is_locator, station_id, station_name,
                       solar_system_name, security, constellation_name, region_name,
                       solar_system_id, constellation_id, region_id
                FROM sde_agent
                """ + which;
        synchronized (database) {
            Connection connection = database.connection();
            List<AgentRow> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                int index = 1;
                for (long parameter : parameters) {
                    ps.setLong(index++, parameter);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(read(rs));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to list agents", e);
            }
            return result;
        }
    }

    private static AgentRow read(ResultSet rs) throws SQLException {
        return new AgentRow(
                rs.getLong("agent_id"),
                rs.getString("agent_name"),
                JdbcUtil.getNullableLong(rs, "corporation_id"),
                rs.getString("corporation_name"),
                JdbcUtil.getNullableLong(rs, "faction_id"),
                rs.getString("faction_name"),
                rs.getString("division_name"),
                rs.getString("agent_type_name"),
                rs.getInt("level"),
                rs.getInt("is_locator") != 0,
                JdbcUtil.getNullableLong(rs, "station_id"),
                rs.getString("station_name"),
                rs.getString("solar_system_name"),
                JdbcUtil.getNullableDouble(rs, "security"),
                rs.getString("constellation_name"),
                rs.getString("region_name"),
                JdbcUtil.getNullableLong(rs, "solar_system_id"),
                JdbcUtil.getNullableLong(rs, "constellation_id"),
                JdbcUtil.getNullableLong(rs, "region_id")
        );
    }
}

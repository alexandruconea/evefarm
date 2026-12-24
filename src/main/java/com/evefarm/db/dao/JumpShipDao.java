package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.model.JumpShip;
import com.evefarm.model.SkillRequirement;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class JumpShipDao {

    private final Database database;

    public JumpShipDao(Database database) {
        this.database = database;
    }

    public void replaceAll(List<JumpShip> ships) {
        database.transaction("Failed to save the ships with a jump drive", connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.executeUpdate("DELETE FROM sde_jump_ship");
                statement.executeUpdate("DELETE FROM sde_jump_ship_skill");
            }
            try (PreparedStatement insert = connection.prepareStatement("""
                    INSERT INTO sde_jump_ship(type_id, name, group_id, group_name, jump_range, fuel_type_id,
                                              fuel_name, fuel_volume, fuel_per_light_year, fuel_saving, fuel_bay,
                                              fatigue_share, low_slots, allowed_in_high_security)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """);
                 PreparedStatement skill = connection.prepareStatement(
                         "INSERT INTO sde_jump_ship_skill(type_id, skill_id, level) VALUES (?, ?, ?)")) {
                for (JumpShip ship : ships) {
                    insert.setInt(1, ship.typeId());
                    insert.setString(2, ship.name());
                    insert.setInt(3, ship.groupId());
                    insert.setString(4, ship.group());
                    insert.setDouble(5, ship.range());
                    insert.setInt(6, ship.fuel().typeId());
                    insert.setString(7, ship.fuel().name());
                    insert.setDouble(8, ship.fuel().volume());
                    insert.setDouble(9, ship.fuelPerLightYear());
                    insert.setDouble(10, ship.fuelSaving());
                    insert.setDouble(11, ship.fuelBay());
                    insert.setDouble(12, ship.fatigueShare());
                    insert.setInt(13, ship.lowSlots());
                    insert.setBoolean(14, ship.allowedInHighSecurity());
                    insert.addBatch();
                    for (SkillRequirement needed : ship.skills()) {
                        skill.setInt(1, ship.typeId());
                        skill.setInt(2, needed.skillId());
                        skill.setInt(3, needed.level());
                        skill.addBatch();
                    }
                }
                insert.executeBatch();
                skill.executeBatch();
            }
        });
    }

    public List<JumpShip> list() {
        synchronized (database) {
            try (Statement statement = database.connection().createStatement()) {
                Map<Integer, List<SkillRequirement>> skills = new HashMap<>();
                try (ResultSet rs = statement.executeQuery(
                        "SELECT type_id, skill_id, level FROM sde_jump_ship_skill ORDER BY type_id, skill_id")) {
                    while (rs.next()) {
                        skills.computeIfAbsent(rs.getInt("type_id"), id -> new ArrayList<>())
                                .add(new SkillRequirement(rs.getInt("skill_id"), rs.getInt("level")));
                    }
                }
                List<JumpShip> ships = new ArrayList<>();
                try (ResultSet rs = statement.executeQuery("""
                        SELECT * FROM sde_jump_ship
                        ORDER BY jump_range DESC, fuel_saving DESC, group_name, name
                        """)) {
                    while (rs.next()) {
                        int typeId = rs.getInt("type_id");
                        ships.add(new JumpShip(typeId, rs.getString("name"), rs.getInt("group_id"),
                                rs.getString("group_name"), rs.getDouble("jump_range"),
                                new JumpShip.Fuel(rs.getInt("fuel_type_id"), rs.getString("fuel_name"),
                                        rs.getDouble("fuel_volume")), rs.getDouble("fuel_per_light_year"),
                                rs.getDouble("fuel_saving"), rs.getDouble("fuel_bay"), rs.getDouble("fatigue_share"),
                                rs.getInt("low_slots"), rs.getBoolean("allowed_in_high_security"),
                                List.copyOf(skills.getOrDefault(typeId, List.of()))));
                    }
                }
                return ships;
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read the ships with a jump drive", e);
            }
        }
    }
}

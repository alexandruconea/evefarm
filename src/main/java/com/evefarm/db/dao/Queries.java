package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.JdbcUtil;
import com.evefarm.model.AssetRow;
import com.evefarm.model.Corporation;
import com.evefarm.model.Party;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

final class Queries {

    @FunctionalInterface
    interface Binder {
        void bind(PreparedStatement ps) throws SQLException;
    }

    @FunctionalInterface
    interface RowReader<T> {
        T read(ResultSet rs) throws SQLException;
    }

    static final String PLACE_COLUMNS = """
             a.location_id,
             COALESCE(l.name, s.name, CASE WHEN a.location_id IS NULL THEN 'Unknown'
                                           ELSE 'Location #' || a.location_id END) AS location_name,
             COALESCE(l.type_id, s.type_id) AS location_type_id
            """;
    static final String PLACE_TABLES = """
            LEFT JOIN location_cache l ON l.location_id = a.location_id
            LEFT JOIN sde_map_station s ON s.station_id = a.location_id
            """;

    private Queries() {
    }

    static <T> List<T> list(Database database, String sql, String what, Binder binder, RowReader<T> reader) {
        synchronized (database) {
            List<T> rows = new ArrayList<>();
            try (PreparedStatement ps = database.connection().prepareStatement(sql)) {
                binder.bind(ps);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        rows.add(reader.read(rs));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read " + what, e);
            }
            return rows;
        }
    }

    static double sum(Database database, String sql, long corporationId) {
        List<Double> sums = list(database, sql, "the totals of corporation " + corporationId,
                ps -> ps.setLong(1, corporationId), rs -> rs.getDouble(1));
        return sums.isEmpty() ? 0 : sums.getFirst();
    }

    static Party party(ResultSet rs, String who) throws SQLException {
        return new Party(JdbcUtil.getNullableLong(rs, who + "_id"), rs.getString(who + "_name"),
                rs.getString(who + "_category"));
    }

    static AssetRow.Place place(ResultSet rs, Map<Long, AssetRow.Place> read) throws SQLException {
        Long id = JdbcUtil.getNullableLong(rs, "location_id");
        AssetRow.Place place = read.get(id);
        if (place == null) {
            place = new AssetRow.Place(id, rs.getString("location_name"),
                    JdbcUtil.getNullableLong(rs, "location_type_id"));
            read.put(id, place);
        }
        return place;
    }

    static String label(String name, String ticker) {
        return new Corporation(0, name, ticker).label();
    }
}

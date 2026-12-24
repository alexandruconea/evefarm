package com.evefarm.db.dao;

import com.evefarm.db.Database;
import com.evefarm.db.JdbcUtil;
import com.evefarm.model.TransactionEntry;
import com.evefarm.model.TransactionRow;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class WalletTransactionDao {

    private final Database database;

    public WalletTransactionDao(Database database) {
        this.database = database;
    }

    public void saveForCharacter(long characterId, List<TransactionEntry> entries) {
        String insertSql = """
                INSERT INTO wallet_transaction(
                  character_id, transaction_id, date, type_id, quantity, price, client_id,
                  location_id, is_buy, is_personal, journal_ref_id)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT(character_id, transaction_id) DO UPDATE SET
                  date = excluded.date,
                  type_id = excluded.type_id,
                  quantity = excluded.quantity,
                  price = excluded.price,
                  client_id = excluded.client_id,
                  location_id = excluded.location_id,
                  is_buy = excluded.is_buy,
                  is_personal = excluded.is_personal,
                  journal_ref_id = excluded.journal_ref_id
                """;
        database.transaction("Failed to save wallet transactions for character " + characterId, connection -> {
            try (PreparedStatement ps = connection.prepareStatement(insertSql)) {
                for (TransactionEntry entry : entries) {
                    ps.setLong(1, characterId);
                    ps.setLong(2, entry.transactionId());
                    ps.setString(3, entry.date());
                    ps.setInt(4, entry.typeId());
                    ps.setLong(5, entry.quantity());
                    ps.setDouble(6, entry.price());
                    JdbcUtil.setNullable(ps, 7, entry.clientId());
                    ps.setLong(8, entry.locationId());
                    ps.setInt(9, entry.isBuy() ? 1 : 0);
                    ps.setInt(10, entry.isPersonal() ? 1 : 0);
                    ps.setLong(11, entry.journalRefId());
                    ps.addBatch();
                }
                ps.executeBatch();
            }
        });
    }

    public List<TransactionRow> listRows() {
        String sql = """
                SELECT t.character_id, c.character_name, t.date, t.type_id,
                       COALESCE(ty.name, 'Type #' || t.type_id) AS type_name,
                       ty.group_name, t.quantity, t.price,
                       CASE WHEN t.client_id IS NULL THEN NULL
                            ELSE COALESCE(en.name, '#' || t.client_id) END AS client_name,
                       t.client_id, en.category AS client_category,
                       COALESCE(l.name, 'Location #' || t.location_id) AS location_name,
                       t.is_buy
                FROM wallet_transaction t
                JOIN characters c ON c.character_id = t.character_id
                LEFT JOIN type_cache ty ON ty.type_id = t.type_id
                LEFT JOIN location_cache l ON l.location_id = t.location_id
                LEFT JOIN entity_name_cache en ON en.entity_id = t.client_id
                WHERE c.removed_at IS NULL
                ORDER BY t.date DESC
                """;

        synchronized (database) {
            Connection connection = database.connection();
            List<TransactionRow> result = new ArrayList<>();
            try (PreparedStatement ps = connection.prepareStatement(sql)) {
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new TransactionRow(
                                rs.getLong("character_id"),
                                rs.getString("character_name"),
                                rs.getString("date"),
                                rs.getInt("type_id"),
                                rs.getString("type_name"),
                                rs.getString("group_name"),
                                rs.getLong("quantity"),
                                rs.getDouble("price"),
                                Queries.party(rs, "client"),
                                rs.getString("location_name"),
                                rs.getInt("is_buy") != 0,
                                false
                        ));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to list wallet transaction rows", e);
            }
            return result;
        }
    }

    public record Sale(long transactionId, Instant date, int typeId, long quantity, double price, long characterId) {
    }

    public record Trade(Instant date, double amount) {
    }

    public List<Trade> findTrades(Collection<Long> characterIds, Instant since) {
        if (characterIds.isEmpty()) {
            return List.of();
        }
        String sql = "SELECT date, quantity, price, is_buy FROM wallet_transaction "
                + "WHERE character_id IN (" + JdbcUtil.placeholders(characterIds.size()) + ") AND date >= ? "
                + "ORDER BY date";
        synchronized (database) {
            List<Trade> result = new ArrayList<>();
            try (PreparedStatement ps = database.connection().prepareStatement(sql)) {
                int index = 1;
                for (Long characterId : characterIds) {
                    ps.setLong(index++, characterId);
                }
                ps.setString(index, since.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        double value = rs.getLong("quantity") * rs.getDouble("price");
                        result.add(new Trade(Instant.parse(rs.getString("date")),
                                rs.getInt("is_buy") != 0 ? -value : value));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read the market transactions", e);
            }
            return result;
        }
    }

    public List<Sale> findSales(Collection<Integer> typeIds) {
        if (typeIds.isEmpty()) {
            return List.of();
        }
        String placeholders = JdbcUtil.placeholders(typeIds.size());
        String sql = "SELECT transaction_id, date, type_id, quantity, price, character_id FROM wallet_transaction "
                + "WHERE is_buy = 0 AND type_id IN (" + placeholders + ") ORDER BY date, transaction_id";
        synchronized (database) {
            List<Sale> result = new ArrayList<>();
            try (PreparedStatement ps = database.connection().prepareStatement(sql)) {
                int index = 1;
                for (Integer typeId : typeIds) {
                    ps.setInt(index++, typeId);
                }
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        result.add(new Sale(rs.getLong("transaction_id"), Instant.parse(rs.getString("date")),
                                rs.getInt("type_id"), rs.getLong("quantity"), rs.getDouble("price"),
                                rs.getLong("character_id")));
                    }
                }
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read the market sales", e);
            }
            return result;
        }
    }

    public Map<Integer, Long> soldUnits(Instant from, Instant to) {
        String sql = """
                SELECT type_id, SUM(quantity) AS quantity
                FROM wallet_transaction
                WHERE is_buy = 0 AND date >= ? AND date < ?
                GROUP BY type_id
                """;
        synchronized (database) {
            try (PreparedStatement ps = database.connection().prepareStatement(sql)) {
                ps.setString(1, from.toString());
                ps.setString(2, to.toString());
                Map<Integer, Long> sold = new HashMap<>();
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        sold.put(rs.getInt("type_id"), rs.getLong("quantity"));
                    }
                }
                return sold;
            } catch (SQLException e) {
                throw new IllegalStateException("Failed to read the market sales", e);
            }
        }
    }
}

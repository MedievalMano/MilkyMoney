package com.kasarlar.milkymoney.storage;

import com.kasarlar.milkymoney.economy.Account;
import com.kasarlar.milkymoney.economy.Transaction;

import java.io.File;
import java.sql.*;
import java.time.LocalDate;
import java.util.*;
import java.util.logging.Logger;

public class SQLiteStorage {

    private Connection connection;
    private final File dataFile;
    private final Logger logger;

    public SQLiteStorage(File dataFolder, Logger logger) {
        this.dataFile = new File(dataFolder, "economy.db");
        this.logger = logger;
    }

    public void initialize() throws SQLException {
        connection = DriverManager.getConnection("jdbc:sqlite:" + dataFile.getAbsolutePath());
        connection.setAutoCommit(true);

        try (Statement stmt = connection.createStatement()) {
            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS accounts (" +
                "uuid VARCHAR(36) PRIMARY KEY, " +
                "balance REAL DEFAULT 0, " +
                "total_earned REAL DEFAULT 0, " +
                "total_spent REAL DEFAULT 0, " +
                "created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP)"
            );

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS daily_earnings (" +
                "uuid VARCHAR(36), " +
                "category VARCHAR(20), " +
                "earned_today REAL DEFAULT 0, " +
                "reset_date TEXT, " +
                "PRIMARY KEY (uuid, category, reset_date))"
            );

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS earning_history (" +
                "id INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "uuid VARCHAR(36), " +
                "category VARCHAR(20), " +
                "amount REAL, " +
                "source VARCHAR(50), " +
                "timestamp TIMESTAMP DEFAULT CURRENT_TIMESTAMP)"
            );

            stmt.executeUpdate(
                "CREATE TABLE IF NOT EXISTS chunk_mining_stats (" +
                "world VARCHAR(50), " +
                "chunk_x INT, " +
                "chunk_z INT, " +
                "ores_mined INT DEFAULT 0, " +
                "reset_date TEXT, " +
                "PRIMARY KEY (world, chunk_x, chunk_z, reset_date))"
            );
        }

        logger.info("SQLite veritabanı başlatıldı: " + dataFile.getAbsolutePath());
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) {
                connection.close();
            }
        } catch (SQLException e) {
            logger.warning("Veritabanı kapatılırken hata: " + e.getMessage());
        }
    }

    // ==================== ACCOUNT ====================

    public Account getAccount(UUID uuid) {
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT balance, total_earned, total_spent FROM accounts WHERE uuid = ?")) {
            ps.setString(1, uuid.toString());
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return new Account(uuid, rs.getDouble("balance"),
                    rs.getDouble("total_earned"), rs.getDouble("total_spent"));
            }
        } catch (SQLException e) {
            logger.warning("Hesap okuma hatası: " + e.getMessage());
        }
        return null;
    }

    public Account createAccount(UUID uuid, double startingBalance) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT OR IGNORE INTO accounts (uuid, balance) VALUES (?, ?)")) {
            ps.setString(1, uuid.toString());
            ps.setDouble(2, startingBalance);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Hesap oluşturma hatası: " + e.getMessage());
        }
        return getAccount(uuid);
    }

    public void saveAccount(Account account) {
        try (PreparedStatement ps = connection.prepareStatement(
                "UPDATE accounts SET balance = ?, total_earned = ?, total_spent = ? WHERE uuid = ?")) {
            ps.setDouble(1, account.getBalance());
            ps.setDouble(2, account.getTotalEarned());
            ps.setDouble(3, account.getTotalSpent());
            ps.setString(4, account.getUuid().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Hesap kaydetme hatası: " + e.getMessage());
        }
    }

    // ==================== DAILY EARNINGS ====================

    public double getDailyEarning(UUID uuid, String category) {
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT earned_today FROM daily_earnings WHERE uuid = ? AND category = ? AND reset_date = ?")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, category);
            ps.setString(3, today);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getDouble("earned_today");
            }
        } catch (SQLException e) {
            logger.warning("Günlük kazanç okuma hatası: " + e.getMessage());
        }
        return 0.0;
    }

    public void addDailyEarning(UUID uuid, String category, double amount) {
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO daily_earnings (uuid, category, earned_today, reset_date) VALUES (?, ?, ?, ?) " +
                "ON CONFLICT(uuid, category, reset_date) DO UPDATE SET earned_today = earned_today + ?")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, category);
            ps.setDouble(3, amount);
            ps.setString(4, today);
            ps.setDouble(5, amount);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Günlük kazanç ekleme hatası: " + e.getMessage());
        }
    }

    public void resetDailyEarnings(UUID uuid) {
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "DELETE FROM daily_earnings WHERE uuid = ? AND reset_date = ?")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, today);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Günlük kazanç sıfırlama hatası: " + e.getMessage());
        }
    }

    // ==================== EARNING HISTORY ====================

    public void logTransaction(Transaction tx) {
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO earning_history (uuid, category, amount, source) VALUES (?, ?, ?, ?)")) {
            ps.setString(1, tx.playerUuid().toString());
            ps.setString(2, tx.category());
            ps.setDouble(3, tx.amount());
            ps.setString(4, tx.source());
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.warning("İşlem kaydı hatası: " + e.getMessage());
        }
    }

    public Map<String, Double> getPlayerStats(UUID uuid) {
        Map<String, Double> stats = new LinkedHashMap<>();
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT category, earned_today FROM daily_earnings WHERE uuid = ? AND reset_date = ?")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, today);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                stats.put(rs.getString("category"), rs.getDouble("earned_today"));
            }
        } catch (SQLException e) {
            logger.warning("İstatistik okuma hatası: " + e.getMessage());
        }
        return stats;
    }

    // ==================== CHUNK MINING ====================

    public int getChunkOresMined(String world, int chunkX, int chunkZ) {
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT ores_mined FROM chunk_mining_stats WHERE world = ? AND chunk_x = ? AND chunk_z = ? AND reset_date = ?")) {
            ps.setString(1, world);
            ps.setInt(2, chunkX);
            ps.setInt(3, chunkZ);
            ps.setString(4, today);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) {
                return rs.getInt("ores_mined");
            }
        } catch (SQLException e) {
            logger.warning("Chunk madencilik okuma hatası: " + e.getMessage());
        }
        return 0;
    }

    public void incrementChunkOres(String world, int chunkX, int chunkZ) {
        String today = LocalDate.now().toString();
        try (PreparedStatement ps = connection.prepareStatement(
                "INSERT INTO chunk_mining_stats (world, chunk_x, chunk_z, ores_mined, reset_date) VALUES (?, ?, ?, 1, ?) " +
                "ON CONFLICT(world, chunk_x, chunk_z, reset_date) DO UPDATE SET ores_mined = ores_mined + 1")) {
            ps.setString(1, world);
            ps.setInt(2, chunkX);
            ps.setInt(3, chunkZ);
            ps.setString(4, today);
            ps.executeUpdate();
        } catch (SQLException e) {
            logger.warning("Chunk ore artırma hatası: " + e.getMessage());
        }
    }

    // ==================== LEADERBOARD ====================

    public List<Map.Entry<String, Double>> getTopBalances(int limit) {
        List<Map.Entry<String, Double>> top = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(
                "SELECT uuid, balance FROM accounts ORDER BY balance DESC LIMIT ?")) {
            ps.setInt(1, limit);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) {
                top.add(Map.entry(rs.getString("uuid"), rs.getDouble("balance")));
            }
        } catch (SQLException e) {
            logger.warning("Leaderboard okuma hatası: " + e.getMessage());
        }
        return top;
    }
}

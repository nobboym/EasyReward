// src/main/java/RewardStorage.java
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.*;
import java.util.UUID;

public final class RewardStorage {

    private final JavaPlugin plugin;
    private Connection connection;
    private String playersTable;
    private String dailyClaimsTable;
    private String rankClaimsTable;

    public RewardStorage(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public boolean init() {
        try {
            FileConfiguration cfg = plugin.getConfig();
            String prefix = cfg.getString("storage.table-prefix", "easyreward_");
            if (!prefix.matches("[A-Za-z0-9_]+"))
                throw new IllegalArgumentException(
                        "storage.table-prefix may contain only letters, numbers, and underscores");
            playersTable = prefix + "players";
            dailyClaimsTable = prefix + "daily_claims";
            rankClaimsTable = prefix + "rank_claims";
            String type = cfg.getString("storage.type", "sqlite").toLowerCase();

            if (type.equals("mysql")) {
                String host = cfg.getString("storage.mysql.host", "localhost");
                int port = cfg.getInt("storage.mysql.port", 3306);
                String db = cfg.getString("storage.mysql.database", "easyreward");
                String user = cfg.getString("storage.mysql.username", "root");
                String pass = cfg.getString("storage.mysql.password", "password");
                String url =
                        "jdbc:mysql://"
                                + host
                                + ":"
                                + port
                                + "/"
                                + db
                                + "?useSSL=false&autoReconnect=true&allowPublicKeyRetrieval=true";
                connection = DriverManager.getConnection(url, user, pass);
            } else {
                File db =
                        new File(
                                plugin.getDataFolder(),
                                cfg.getString("storage.sqlite-file", "easyreward.db"));
                connection = DriverManager.getConnection("jdbc:sqlite:" + db.getAbsolutePath());
            }

            setupTables();
            return true;
        } catch (Exception e) {
            plugin.getLogger().severe("Storage error: " + e.getMessage());
            return false;
        }
    }

    private void setupTables() throws SQLException {
        try (Statement st = connection.createStatement()) {
            st.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS %s (
                      uuid VARCHAR(36) PRIMARY KEY,
                      streak INTEGER NOT NULL DEFAULT 0,
                      last_claim BIGINT NOT NULL DEFAULT 0,
                      last_join BIGINT NOT NULL DEFAULT 0
                    )
                    """
                            .formatted(playersTable));

            st.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS %s (
                      uuid VARCHAR(36) NOT NULL,
                      day_id INTEGER NOT NULL,
                      claimed_at BIGINT NOT NULL,
                      PRIMARY KEY (uuid, day_id)
                    )
                    """
                            .formatted(dailyClaimsTable));

            st.executeUpdate(
                    """
                    CREATE TABLE IF NOT EXISTS %s (
                      uuid VARCHAR(36) NOT NULL,
                      reward_id VARCHAR(128) NOT NULL,
                      claimed_at BIGINT NOT NULL,
                      PRIMARY KEY (uuid, reward_id)
                    )
                    """
                            .formatted(rankClaimsTable));
        }
    }

    private boolean isMySQL() {
        try {
            return connection != null
                    && connection.getMetaData().getURL().startsWith("jdbc:mysql:");
        } catch (SQLException e) {
            return false;
        }
    }

    private void upsertPlayer(UUID uuid) {
        try {
            if (isMySQL()) {
                try (PreparedStatement ps =
                        connection.prepareStatement(
                                """
                                INSERT INTO %s (uuid, streak, last_claim, last_join)
                                VALUES (?, 0, 0, 0)
                                ON DUPLICATE KEY UPDATE uuid=uuid
                                """
                                        .formatted(playersTable))) {
                    ps.setString(1, uuid.toString());
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps =
                        connection.prepareStatement(
                                """
                                INSERT OR IGNORE INTO %s (uuid, streak, last_claim, last_join)
                                VALUES (?, 0, 0, 0)
                                """
                                        .formatted(playersTable))) {
                    ps.setString(1, uuid.toString());
                    ps.executeUpdate();
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    public int getStreak(UUID uuid) {
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "SELECT streak FROM " + playersTable + " WHERE uuid=?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getInt("streak");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
        return 0;
    }

    public void setStreak(UUID uuid, int streak) {
        upsertPlayer(uuid);
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "UPDATE " + playersTable + " SET streak=? WHERE uuid=?")) {
            ps.setInt(1, streak);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    public long getLastClaim(UUID uuid) {
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "SELECT last_claim FROM " + playersTable + " WHERE uuid=?")) {
            ps.setString(1, uuid.toString());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("last_claim");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
        return 0L;
    }

    public void setLastClaim(UUID uuid, long time) {
        upsertPlayer(uuid);
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "UPDATE " + playersTable + " SET last_claim=? WHERE uuid=?")) {
            ps.setLong(1, time);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    public void setLastJoin(UUID uuid, long time) {
        upsertPlayer(uuid);
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "UPDATE " + playersTable + " SET last_join=? WHERE uuid=?")) {
            ps.setLong(1, time);
            ps.setString(2, uuid.toString());
            ps.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    public boolean hasDailyClaim(UUID uuid, int day) {
        return getDailyClaim(uuid, day) > 0;
    }

    public long getDailyClaim(UUID uuid, int day) {
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "SELECT claimed_at FROM "
                                + dailyClaimsTable
                                + " WHERE uuid=? AND day_id=?")) {
            ps.setString(1, uuid.toString());
            ps.setInt(2, day);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("claimed_at");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
        return 0L;
    }

    // Serialize competing claims for the same player before checking eligibility.
    // Keep callbacks to game commands and inventory changes outside the transaction.
    boolean recordClaim(UUID uuid, java.util.function.BooleanSupplier eligible, Runnable record) {
        try {
            connection.setAutoCommit(false);
            try {
                upsertPlayer(uuid);
                if (!eligible.getAsBoolean()) {
                    connection.rollback();
                    return false;
                }
                record.run();
                connection.commit();
                return true;
            } catch (RuntimeException | SQLException failure) {
                connection.rollback();
                throw failure;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Could not save claim", failure);
        }
    }

    public void setDailyClaim(UUID uuid, int day, long claimedAt) {
        upsertPlayer(uuid);
        try {
            if (isMySQL()) {
                try (PreparedStatement ps =
                        connection.prepareStatement(
                                """
                                INSERT INTO %s (uuid, day_id, claimed_at)
                                VALUES (?, ?, ?)
                                ON DUPLICATE KEY UPDATE claimed_at=VALUES(claimed_at)
                                """
                                        .formatted(dailyClaimsTable))) {
                    ps.setString(1, uuid.toString());
                    ps.setInt(2, day);
                    ps.setLong(3, claimedAt);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps =
                        connection.prepareStatement(
                                """
                                INSERT INTO %s (uuid, day_id, claimed_at)
                                VALUES (?, ?, ?)
                                ON CONFLICT(uuid, day_id) DO UPDATE SET claimed_at=excluded.claimed_at
                                """
                                        .formatted(dailyClaimsTable))) {
                    ps.setString(1, uuid.toString());
                    ps.setInt(2, day);
                    ps.setLong(3, claimedAt);
                    ps.executeUpdate();
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    public long getRankClaim(UUID uuid, String rewardId) {
        try (PreparedStatement ps =
                connection.prepareStatement(
                        "SELECT claimed_at FROM "
                                + rankClaimsTable
                                + " WHERE uuid=? AND reward_id=?")) {
            ps.setString(1, uuid.toString());
            ps.setString(2, rewardId);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) return rs.getLong("claimed_at");
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
        return 0L;
    }

    public boolean hasRankClaim(UUID uuid, String rewardId) {
        return getRankClaim(uuid, rewardId) > 0L;
    }

    public void setRankClaim(UUID uuid, String rewardId, long claimedAt) {
        upsertPlayer(uuid);
        try {
            if (isMySQL()) {
                try (PreparedStatement ps =
                        connection.prepareStatement(
                                """
                                INSERT INTO %s (uuid, reward_id, claimed_at)
                                VALUES (?, ?, ?)
                                ON DUPLICATE KEY UPDATE claimed_at=VALUES(claimed_at)
                                """
                                        .formatted(rankClaimsTable))) {
                    ps.setString(1, uuid.toString());
                    ps.setString(2, rewardId);
                    ps.setLong(3, claimedAt);
                    ps.executeUpdate();
                }
            } else {
                try (PreparedStatement ps =
                        connection.prepareStatement(
                                """
                                INSERT INTO %s (uuid, reward_id, claimed_at)
                                VALUES (?, ?, ?)
                                ON CONFLICT(uuid, reward_id) DO UPDATE SET claimed_at=excluded.claimed_at
                                """
                                        .formatted(rankClaimsTable))) {
                    ps.setString(1, uuid.toString());
                    ps.setString(2, rewardId);
                    ps.setLong(3, claimedAt);
                    ps.executeUpdate();
                }
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    public void resetAll(UUID uuid) {
        try (PreparedStatement ps1 =
                        connection.prepareStatement(
                                "DELETE FROM " + dailyClaimsTable + " WHERE uuid=?");
                PreparedStatement ps2 =
                        connection.prepareStatement(
                                "DELETE FROM " + rankClaimsTable + " WHERE uuid=?");
                PreparedStatement ps3 =
                        connection.prepareStatement(
                                "UPDATE "
                                        + playersTable
                                        + " SET streak=0,last_claim=0,last_join=0 WHERE uuid=?")) {
            ps1.setString(1, uuid.toString());
            ps2.setString(1, uuid.toString());
            ps3.setString(1, uuid.toString());
            ps1.executeUpdate();
            ps2.executeUpdate();
            ps3.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("Reward storage failed", failure);
        }
    }

    /** Starts a fresh daily cycle while retaining rank claim history. */
    public void resetDailyCycle(UUID uuid) {
        try (PreparedStatement claims =
                        connection.prepareStatement(
                                "DELETE FROM " + dailyClaimsTable + " WHERE uuid=?");
                PreparedStatement player =
                        connection.prepareStatement(
                                "UPDATE "
                                        + playersTable
                                        + " SET streak=0,last_claim=0 WHERE uuid=?")) {
            claims.setString(1, uuid.toString());
            player.setString(1, uuid.toString());
            claims.executeUpdate();
            player.executeUpdate();
        } catch (SQLException exception) {
            throw new IllegalStateException("Could not reset daily cycle", exception);
        }
    }

    public void close() {
        try {
            if (connection != null && !connection.isClosed()) connection.close();
        } catch (SQLException ignored) {
        }
    }
}

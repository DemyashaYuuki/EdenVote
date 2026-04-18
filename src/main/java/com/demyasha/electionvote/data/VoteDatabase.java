package com.demyasha.electionvote.data;

import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public final class VoteDatabase {
    private final JavaPlugin plugin;
    private final String jdbcUrl;

    public VoteDatabase(JavaPlugin plugin) {
        this.plugin = plugin;
        File dbFile = new File(plugin.getDataFolder(), "votes.db");
        this.jdbcUrl = "jdbc:sqlite:" + dbFile.getAbsolutePath();
    }

    public void initialize() throws SQLException {
        try (Connection connection = getConnection();
             Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS player_votes (
                        uuid TEXT PRIMARY KEY,
                        player_name TEXT NOT NULL,
                        candidate TEXT NOT NULL,
                        round_number INTEGER NOT NULL,
                        voted_at TEXT NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS vote_log (
                        id INTEGER PRIMARY KEY AUTOINCREMENT,
                        uuid TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        candidate TEXT NOT NULL,
                        round_number INTEGER NOT NULL,
                        voted_at TEXT NOT NULL
                    )
                    """);
        }
    }

    private Connection getConnection() throws SQLException {
        return DriverManager.getConnection(jdbcUrl);
    }

    public synchronized boolean hasVoted(UUID uuid, int round) {
        String sql = "SELECT 1 FROM player_votes WHERE uuid = ? AND round_number = ? LIMIT 1";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setInt(2, round);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next();
            }
        } catch (SQLException exception) {
            plugin.getLogger().severe("Failed to check vote state: " + exception.getMessage());
            return false;
        }
    }

    public synchronized Optional<String> getVoteCandidate(UUID uuid, int round) {
        String sql = "SELECT candidate FROM player_votes WHERE uuid = ? AND round_number = ? LIMIT 1";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            statement.setInt(2, round);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return Optional.ofNullable(resultSet.getString("candidate"));
                }
            }
        } catch (SQLException exception) {
            plugin.getLogger().severe("Failed to fetch player vote: " + exception.getMessage());
        }
        return Optional.empty();
    }

    public synchronized boolean castVote(Player player, String candidate, int round) {
        if (hasVoted(player.getUniqueId(), round)) {
            return false;
        }

        String timestamp = Instant.now().toString();
        String insertCurrent = "INSERT INTO player_votes(uuid, player_name, candidate, round_number, voted_at) VALUES(?, ?, ?, ?, ?)";
        String insertLog = "INSERT INTO vote_log(uuid, player_name, candidate, round_number, voted_at) VALUES(?, ?, ?, ?, ?)";

        try (Connection connection = getConnection()) {
            connection.setAutoCommit(false);
            try (PreparedStatement currentStatement = connection.prepareStatement(insertCurrent);
                 PreparedStatement logStatement = connection.prepareStatement(insertLog)) {
                currentStatement.setString(1, player.getUniqueId().toString());
                currentStatement.setString(2, player.getName());
                currentStatement.setString(3, candidate);
                currentStatement.setInt(4, round);
                currentStatement.setString(5, timestamp);
                currentStatement.executeUpdate();

                logStatement.setString(1, player.getUniqueId().toString());
                logStatement.setString(2, player.getName());
                logStatement.setString(3, candidate);
                logStatement.setInt(4, round);
                logStatement.setString(5, timestamp);
                logStatement.executeUpdate();

                connection.commit();
                return true;
            } catch (SQLException exception) {
                connection.rollback();
                throw exception;
            } finally {
                connection.setAutoCommit(true);
            }
        } catch (SQLException exception) {
            plugin.getLogger().severe("Failed to cast vote: " + exception.getMessage());
            return false;
        }
    }

    public synchronized void clearCurrentVotes() {
        String sql = "DELETE FROM player_votes";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        } catch (SQLException exception) {
            plugin.getLogger().severe("Failed to clear current votes: " + exception.getMessage());
        }
    }

    public synchronized Map<String, List<String>> getVotersByCandidate(int round) {
        Map<String, List<String>> result = new LinkedHashMap<>();
        String sql = "SELECT candidate, player_name FROM player_votes WHERE round_number = ? ORDER BY player_name COLLATE NOCASE ASC";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, round);
            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    String candidate = resultSet.getString("candidate");
                    String playerName = resultSet.getString("player_name");
                    result.computeIfAbsent(candidate, ignored -> new ArrayList<>()).add(playerName);
                }
            }
        } catch (SQLException exception) {
            plugin.getLogger().severe("Failed to load vote statistics: " + exception.getMessage());
        }
        return result;
    }

    public synchronized int countVotes(int round) {
        String sql = "SELECT COUNT(*) FROM player_votes WHERE round_number = ?";
        try (Connection connection = getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, round);
            try (ResultSet resultSet = statement.executeQuery()) {
                if (resultSet.next()) {
                    return resultSet.getInt(1);
                }
            }
        } catch (SQLException exception) {
            plugin.getLogger().severe("Failed to count votes: " + exception.getMessage());
        }
        return 0;
    }
}

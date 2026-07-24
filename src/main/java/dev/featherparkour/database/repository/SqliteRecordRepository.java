package dev.featherparkour.database.repository;

import dev.featherparkour.database.DatabaseException;
import dev.featherparkour.database.DatabaseManager;
import dev.featherparkour.record.PlayerRecord;
import dev.featherparkour.record.RecordUpdateResult;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** SQLite implementation for atomic personal-best writes. */
public final class SqliteRecordRepository implements RecordRepository {
    private static final String SELECT_RECORD = """
            SELECT course_id, player_uuid, player_name, best_time_ms, achieved_at
            FROM player_records
            WHERE course_id = ? AND player_uuid = ?
            """;
    private static final String INSERT_RECORD = """
            INSERT INTO player_records (
                course_id, player_uuid, player_name, best_time_ms, achieved_at
            ) VALUES (?, ?, ?, ?, ?)
            """;
    private static final String UPDATE_RECORD = """
            UPDATE player_records
            SET player_name = ?, best_time_ms = ?, achieved_at = ?
            WHERE course_id = ? AND player_uuid = ?
            """;
    private static final String UPDATE_PLAYER_NAME = """
            UPDATE player_records
            SET player_name = ?
            WHERE course_id = ? AND player_uuid = ?
            """;

    private final DatabaseManager database;

    public SqliteRecordRepository(final DatabaseManager database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    @Override
    public CompletableFuture<Optional<PlayerRecord>> find(
            final UUID courseId,
            final UUID playerId) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(playerId, "playerId");
        return this.database.execute(connection -> findSync(connection, courseId, playerId));
    }

    @Override
    public CompletableFuture<RecordUpdateResult> saveIfBetter(final PlayerRecord candidate) {
        Objects.requireNonNull(candidate, "candidate");
        return this.database.execute(connection -> RepositoryTransactions.run(connection, () -> {
            final Optional<PlayerRecord> existing = findSync(
                    connection, candidate.courseId(), candidate.playerId());
            if (existing.isPresent()
                    && existing.orElseThrow().bestTimeMillis() <= candidate.bestTimeMillis()) {
                final PlayerRecord current = existing.orElseThrow();
                final PlayerRecord stored = updatePlayerNameIfNeeded(
                        connection,
                        current,
                        candidate.playerName());
                return new RecordUpdateResult(
                        false,
                        OptionalLong.of(current.bestTimeMillis()),
                        stored);
            }

            if (existing.isEmpty()) {
                insert(connection, candidate);
                return new RecordUpdateResult(true, OptionalLong.empty(), candidate);
            }

            update(connection, candidate);
            return new RecordUpdateResult(
                    true,
                    OptionalLong.of(existing.orElseThrow().bestTimeMillis()),
                    candidate);
        }));
    }

    private static Optional<PlayerRecord> findSync(
            final Connection connection,
            final UUID courseId,
            final UUID playerId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(SELECT_RECORD)) {
            statement.setString(1, courseId.toString());
            statement.setString(2, playerId.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                final PlayerRecord record = readRecord(result);
                if (result.next()) {
                    throw new DatabaseException("Duplicate player record primary key");
                }
                return Optional.of(record);
            }
        }
    }

    private static void insert(final Connection connection, final PlayerRecord record)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(INSERT_RECORD)) {
            bindInsert(statement, record);
            if (statement.executeUpdate() != 1) {
                throw new DatabaseException("Could not insert player record");
            }
        }
    }

    private static void update(final Connection connection, final PlayerRecord record)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_RECORD)) {
            statement.setString(1, record.playerName());
            statement.setLong(2, record.bestTimeMillis());
            statement.setLong(3, record.achievedAt().toEpochMilli());
            statement.setString(4, record.courseId().toString());
            statement.setString(5, record.playerId().toString());
            if (statement.executeUpdate() != 1) {
                throw new DatabaseException("Could not update player record");
            }
        }
    }

    private static PlayerRecord updatePlayerNameIfNeeded(
            final Connection connection,
            final PlayerRecord current,
            final String playerName) throws SQLException {
        if (current.playerName().equals(playerName)) {
            return current;
        }
        try (PreparedStatement statement = connection.prepareStatement(UPDATE_PLAYER_NAME)) {
            statement.setString(1, playerName);
            statement.setString(2, current.courseId().toString());
            statement.setString(3, current.playerId().toString());
            if (statement.executeUpdate() != 1) {
                throw new DatabaseException("Could not update player record name");
            }
        }
        return new PlayerRecord(
                current.courseId(),
                current.playerId(),
                playerName,
                current.bestTimeMillis(),
                current.achievedAt());
    }

    private static void bindInsert(
            final PreparedStatement statement,
            final PlayerRecord record) throws SQLException {
        statement.setString(1, record.courseId().toString());
        statement.setString(2, record.playerId().toString());
        statement.setString(3, record.playerName());
        statement.setLong(4, record.bestTimeMillis());
        statement.setLong(5, record.achievedAt().toEpochMilli());
    }

    static PlayerRecord readRecord(final ResultSet result) throws SQLException {
        return new PlayerRecord(
                UUID.fromString(result.getString("course_id")),
                UUID.fromString(result.getString("player_uuid")),
                result.getString("player_name"),
                result.getLong("best_time_ms"),
                Instant.ofEpochMilli(result.getLong("achieved_at")));
    }
}

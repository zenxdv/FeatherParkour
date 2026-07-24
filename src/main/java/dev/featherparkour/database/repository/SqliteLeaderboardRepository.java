package dev.featherparkour.database.repository;

import dev.featherparkour.database.DatabaseManager;
import dev.featherparkour.record.LeaderboardEntry;
import dev.featherparkour.record.PlayerRecord;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** SQLite implementation for deterministic leaderboard and rank queries. */
public final class SqliteLeaderboardRepository implements LeaderboardRepository {
    private static final String SELECT_TOP = """
            SELECT course_id, player_uuid, player_name, best_time_ms, achieved_at
            FROM player_records
            WHERE course_id = ?
            ORDER BY best_time_ms ASC, achieved_at ASC, player_uuid ASC
            LIMIT ?
            """;
    private static final String SELECT_RANK = """
            SELECT ranked.position
            FROM (
                SELECT player_uuid,
                       ROW_NUMBER() OVER (
                           ORDER BY best_time_ms ASC, achieved_at ASC, player_uuid ASC
                       ) AS position
                FROM player_records
                WHERE course_id = ?
            ) AS ranked
            WHERE ranked.player_uuid = ?
            """;

    private final DatabaseManager database;

    public SqliteLeaderboardRepository(final DatabaseManager database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    @Override
    public CompletableFuture<List<LeaderboardEntry>> findTop(
            final UUID courseId,
            final int limit) {
        Objects.requireNonNull(courseId, "courseId");
        if (limit < 1 || limit > 100) {
            throw new IllegalArgumentException("limit must be between 1 and 100");
        }

        return this.database.execute(connection -> {
            final List<LeaderboardEntry> entries = new ArrayList<>();
            try (PreparedStatement statement = connection.prepareStatement(SELECT_TOP)) {
                statement.setString(1, courseId.toString());
                statement.setInt(2, limit);
                try (ResultSet result = statement.executeQuery()) {
                    int rank = 1;
                    while (result.next()) {
                        final PlayerRecord record = SqliteRecordRepository.readRecord(result);
                        entries.add(new LeaderboardEntry(rank++, record));
                    }
                }
            }
            return List.copyOf(entries);
        });
    }

    @Override
    public CompletableFuture<OptionalInt> findRank(
            final UUID courseId,
            final UUID playerId) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(playerId, "playerId");
        return this.database.execute(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(SELECT_RANK)) {
                statement.setString(1, courseId.toString());
                statement.setString(2, playerId.toString());
                try (ResultSet result = statement.executeQuery()) {
                    return result.next()
                            ? OptionalInt.of(result.getInt("position"))
                            : OptionalInt.empty();
                }
            }
        });
    }
}

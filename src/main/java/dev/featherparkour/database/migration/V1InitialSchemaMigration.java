package dev.featherparkour.database.migration;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

/** Creates FeatherParkour's initial courses, checkpoints, records, and leaderboards schema. */
public final class V1InitialSchemaMigration implements DatabaseMigration {
    @Override
    public int version() {
        return 1;
    }

    @Override
    public void apply(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE courses (
                        id TEXT PRIMARY KEY,
                        name TEXT NOT NULL,
                        normalized_name TEXT NOT NULL UNIQUE,
                        world_uuid TEXT NOT NULL,
                        world_name TEXT NOT NULL,
                        start_block_x INTEGER,
                        start_block_y INTEGER,
                        start_block_z INTEGER,
                        start_return_x REAL,
                        start_return_y REAL,
                        start_return_z REAL,
                        start_return_yaw REAL,
                        start_return_pitch REAL,
                        finish_block_x INTEGER,
                        finish_block_y INTEGER,
                        finish_block_z INTEGER,
                        fail_height REAL NOT NULL,
                        fail_behavior TEXT NOT NULL,
                        fall_recovery_enabled INTEGER NOT NULL,
                        reset_timer_on_fail INTEGER NOT NULL,
                        teleport_behavior TEXT NOT NULL,
                        checkpoint_particles_enabled INTEGER NOT NULL,
                        checkpoint_sounds_enabled INTEGER NOT NULL,
                        integrity_enabled INTEGER NOT NULL,
                        created_at INTEGER NOT NULL,
                        updated_at INTEGER NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE checkpoints (
                        id TEXT PRIMARY KEY,
                        course_id TEXT NOT NULL,
                        checkpoint_order INTEGER NOT NULL,
                        trigger_x INTEGER NOT NULL,
                        trigger_y INTEGER NOT NULL,
                        trigger_z INTEGER NOT NULL,
                        return_x REAL NOT NULL,
                        return_y REAL NOT NULL,
                        return_z REAL NOT NULL,
                        return_yaw REAL NOT NULL,
                        return_pitch REAL NOT NULL,
                        FOREIGN KEY (course_id)
                            REFERENCES courses(id)
                            ON DELETE CASCADE,
                        UNIQUE (course_id, checkpoint_order),
                        UNIQUE (course_id, trigger_x, trigger_y, trigger_z)
                    )
                    """);
            statement.executeUpdate("""
                    CREATE TABLE player_records (
                        course_id TEXT NOT NULL,
                        player_uuid TEXT NOT NULL,
                        player_name TEXT NOT NULL,
                        best_time_ms INTEGER NOT NULL,
                        achieved_at INTEGER NOT NULL,
                        PRIMARY KEY (course_id, player_uuid),
                        FOREIGN KEY (course_id)
                            REFERENCES courses(id)
                            ON DELETE CASCADE
                    )
                    """);
            statement.executeUpdate("""
                    CREATE INDEX idx_records_leaderboard
                    ON player_records(course_id, best_time_ms, achieved_at, player_uuid)
                    """);
            statement.executeUpdate("""
                    CREATE TABLE leaderboards (
                        course_id TEXT PRIMARY KEY,
                        world_uuid TEXT NOT NULL,
                        world_name TEXT NOT NULL,
                        x REAL NOT NULL,
                        y REAL NOT NULL,
                        z REAL NOT NULL,
                        yaw REAL NOT NULL,
                        pitch REAL NOT NULL,
                        FOREIGN KEY (course_id)
                            REFERENCES courses(id)
                            ON DELETE CASCADE
                    )
                    """);
        }
    }
}

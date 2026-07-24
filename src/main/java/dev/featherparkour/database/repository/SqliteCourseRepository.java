package dev.featherparkour.database.repository;

import dev.featherparkour.course.BlockPosition;
import dev.featherparkour.course.Checkpoint;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseSettings;
import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.LeaderboardLocation;
import dev.featherparkour.course.Position;
import dev.featherparkour.course.TeleportBehavior;
import dev.featherparkour.course.TriggerPoint;
import dev.featherparkour.course.WorldReference;
import dev.featherparkour.database.DatabaseException;
import dev.featherparkour.database.DatabaseManager;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** SQLite implementation that persists a course and its child rows transactionally. */
public final class SqliteCourseRepository implements CourseRepository {
    private static final String SELECT_COURSES = """
            SELECT *
            FROM courses
            ORDER BY normalized_name
            """;
    private static final String SELECT_COURSE_BY_ID = """
            SELECT *
            FROM courses
            WHERE id = ?
            """;
    private static final String SELECT_COURSE_BY_NAME = """
            SELECT *
            FROM courses
            WHERE normalized_name = ?
            """;
    private static final String SELECT_CHECKPOINTS = """
            SELECT *
            FROM checkpoints
            ORDER BY course_id, checkpoint_order
            """;
    private static final String SELECT_CHECKPOINTS_FOR_COURSE = """
            SELECT *
            FROM checkpoints
            WHERE course_id = ?
            ORDER BY checkpoint_order
            """;
    private static final String SELECT_LEADERBOARDS = "SELECT * FROM leaderboards";
    private static final String SELECT_LEADERBOARD_FOR_COURSE = """
            SELECT *
            FROM leaderboards
            WHERE course_id = ?
            """;
    private static final String UPSERT_COURSE = """
            INSERT INTO courses (
                id, name, normalized_name, world_uuid, world_name,
                start_block_x, start_block_y, start_block_z,
                start_return_x, start_return_y, start_return_z,
                start_return_yaw, start_return_pitch,
                finish_block_x, finish_block_y, finish_block_z,
                fail_height, fail_behavior, fall_recovery_enabled,
                reset_timer_on_fail, teleport_behavior,
                checkpoint_particles_enabled, checkpoint_sounds_enabled,
                integrity_enabled, created_at, updated_at
            ) VALUES (
                ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?, ?, ?, ?,
                ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?
            )
            ON CONFLICT(id) DO UPDATE SET
                name = excluded.name,
                normalized_name = excluded.normalized_name,
                world_uuid = excluded.world_uuid,
                world_name = excluded.world_name,
                start_block_x = excluded.start_block_x,
                start_block_y = excluded.start_block_y,
                start_block_z = excluded.start_block_z,
                start_return_x = excluded.start_return_x,
                start_return_y = excluded.start_return_y,
                start_return_z = excluded.start_return_z,
                start_return_yaw = excluded.start_return_yaw,
                start_return_pitch = excluded.start_return_pitch,
                finish_block_x = excluded.finish_block_x,
                finish_block_y = excluded.finish_block_y,
                finish_block_z = excluded.finish_block_z,
                fail_height = excluded.fail_height,
                fail_behavior = excluded.fail_behavior,
                fall_recovery_enabled = excluded.fall_recovery_enabled,
                reset_timer_on_fail = excluded.reset_timer_on_fail,
                teleport_behavior = excluded.teleport_behavior,
                checkpoint_particles_enabled = excluded.checkpoint_particles_enabled,
                checkpoint_sounds_enabled = excluded.checkpoint_sounds_enabled,
                integrity_enabled = excluded.integrity_enabled,
                updated_at = excluded.updated_at
            """;
    private static final String DELETE_CHECKPOINTS =
            "DELETE FROM checkpoints WHERE course_id = ?";
    private static final String INSERT_CHECKPOINT = """
            INSERT INTO checkpoints (
                id, course_id, checkpoint_order,
                trigger_x, trigger_y, trigger_z,
                return_x, return_y, return_z, return_yaw, return_pitch
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;
    private static final String UPSERT_LEADERBOARD = """
            INSERT INTO leaderboards (
                course_id, world_uuid, world_name, x, y, z, yaw, pitch
            ) VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT(course_id) DO UPDATE SET
                world_uuid = excluded.world_uuid,
                world_name = excluded.world_name,
                x = excluded.x,
                y = excluded.y,
                z = excluded.z,
                yaw = excluded.yaw,
                pitch = excluded.pitch
            """;
    private static final String DELETE_LEADERBOARD =
            "DELETE FROM leaderboards WHERE course_id = ?";
    private static final String DELETE_COURSE = "DELETE FROM courses WHERE id = ?";

    private final DatabaseManager database;

    public SqliteCourseRepository(final DatabaseManager database) {
        this.database = Objects.requireNonNull(database, "database");
    }

    @Override
    public CompletableFuture<List<Course>> findAll() {
        return this.database.execute(this::loadAll);
    }

    @Override
    public CompletableFuture<Optional<Course>> findById(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        return this.database.execute(connection ->
                loadOne(connection, SELECT_COURSE_BY_ID, courseId.toString()));
    }

    @Override
    public CompletableFuture<Optional<Course>> findByNormalizedName(
            final String normalizedName) {
        Objects.requireNonNull(normalizedName, "normalizedName");
        return this.database.execute(connection ->
                loadOne(connection, SELECT_COURSE_BY_NAME, normalizedName));
    }

    @Override
    public CompletableFuture<Void> save(final Course course) {
        Objects.requireNonNull(course, "course");
        return this.database.execute(connection -> RepositoryTransactions.run(connection, () -> {
            upsertCourse(connection, course);
            replaceCheckpoints(connection, course);
            replaceLeaderboard(connection, course);
            return null;
        }));
    }

    @Override
    public CompletableFuture<Boolean> delete(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        return this.database.execute(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(DELETE_COURSE)) {
                statement.setString(1, courseId.toString());
                return statement.executeUpdate() == 1;
            }
        });
    }

    private List<Course> loadAll(final Connection connection) throws SQLException {
        final Map<UUID, CourseRow> rows = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_COURSES);
                ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                final CourseRow row = readCourseRow(result);
                rows.put(row.id(), row);
            }
        }
        if (rows.isEmpty()) {
            return List.of();
        }

        final Map<UUID, List<Checkpoint>> checkpoints = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_CHECKPOINTS);
                ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                final Checkpoint checkpoint = readCheckpoint(result);
                checkpoints.computeIfAbsent(checkpoint.courseId(), ignored -> new ArrayList<>())
                        .add(checkpoint);
            }
        }

        final Map<UUID, LeaderboardLocation> leaderboards = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(SELECT_LEADERBOARDS);
                ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                leaderboards.put(
                        UUID.fromString(result.getString("course_id")),
                        readLeaderboard(result));
            }
        }

        return rows.values().stream()
                .map(row -> row.toCourse(
                        checkpoints.getOrDefault(row.id(), List.of()),
                        Optional.ofNullable(leaderboards.get(row.id()))))
                .toList();
    }

    private Optional<Course> loadOne(
            final Connection connection,
            final String query,
            final String value) throws SQLException {
        final CourseRow row;
        try (PreparedStatement statement = connection.prepareStatement(query)) {
            statement.setString(1, value);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                row = readCourseRow(result);
                if (result.next()) {
                    throw new DatabaseException("Expected one course row but found multiple");
                }
            }
        }

        final List<Checkpoint> checkpoints = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_CHECKPOINTS_FOR_COURSE)) {
            statement.setString(1, row.id().toString());
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    checkpoints.add(readCheckpoint(result));
                }
            }
        }

        Optional<LeaderboardLocation> leaderboard = Optional.empty();
        try (PreparedStatement statement = connection.prepareStatement(
                SELECT_LEADERBOARD_FOR_COURSE)) {
            statement.setString(1, row.id().toString());
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    leaderboard = Optional.of(readLeaderboard(result));
                }
            }
        }
        return Optional.of(row.toCourse(checkpoints, leaderboard));
    }

    private static CourseRow readCourseRow(final ResultSet result) throws SQLException {
        return new CourseRow(
                UUID.fromString(result.getString("id")),
                result.getString("name"),
                result.getString("normalized_name"),
                new WorldReference(
                        UUID.fromString(result.getString("world_uuid")),
                        result.getString("world_name")),
                readOptionalStart(result),
                readOptionalFinish(result),
                result.getDouble("fail_height"),
                new CourseSettings(
                        readBoolean(result, "fall_recovery_enabled"),
                        readBoolean(result, "reset_timer_on_fail"),
                        FailBehavior.parse(result.getString("fail_behavior")),
                        TeleportBehavior.parse(result.getString("teleport_behavior")),
                        readBoolean(result, "checkpoint_particles_enabled"),
                        readBoolean(result, "checkpoint_sounds_enabled"),
                        readBoolean(result, "integrity_enabled")),
                Instant.ofEpochMilli(result.getLong("created_at")),
                Instant.ofEpochMilli(result.getLong("updated_at")));
    }

    private static Optional<TriggerPoint> readOptionalStart(final ResultSet result)
            throws SQLException {
        if (result.getObject("start_block_x") == null) {
            ensureAllNull(
                    result,
                    "start_block_y", "start_block_z",
                    "start_return_x", "start_return_y", "start_return_z",
                    "start_return_yaw", "start_return_pitch");
            return Optional.empty();
        }
        ensureAllPresent(
                result,
                "start_block_y", "start_block_z",
                "start_return_x", "start_return_y", "start_return_z",
                "start_return_yaw", "start_return_pitch");
        return Optional.of(new TriggerPoint(
                new BlockPosition(
                        result.getInt("start_block_x"),
                        result.getInt("start_block_y"),
                        result.getInt("start_block_z")),
                new Position(
                        result.getDouble("start_return_x"),
                        result.getDouble("start_return_y"),
                        result.getDouble("start_return_z"),
                        result.getFloat("start_return_yaw"),
                        result.getFloat("start_return_pitch"))));
    }

    private static Optional<BlockPosition> readOptionalFinish(final ResultSet result)
            throws SQLException {
        if (result.getObject("finish_block_x") == null) {
            ensureAllNull(result, "finish_block_y", "finish_block_z");
            return Optional.empty();
        }
        ensureAllPresent(result, "finish_block_y", "finish_block_z");
        return Optional.of(new BlockPosition(
                result.getInt("finish_block_x"),
                result.getInt("finish_block_y"),
                result.getInt("finish_block_z")));
    }

    private static Checkpoint readCheckpoint(final ResultSet result) throws SQLException {
        return new Checkpoint(
                UUID.fromString(result.getString("id")),
                UUID.fromString(result.getString("course_id")),
                result.getInt("checkpoint_order"),
                new TriggerPoint(
                        new BlockPosition(
                                result.getInt("trigger_x"),
                                result.getInt("trigger_y"),
                                result.getInt("trigger_z")),
                        new Position(
                                result.getDouble("return_x"),
                                result.getDouble("return_y"),
                                result.getDouble("return_z"),
                                result.getFloat("return_yaw"),
                                result.getFloat("return_pitch"))));
    }

    private static LeaderboardLocation readLeaderboard(final ResultSet result)
            throws SQLException {
        return new LeaderboardLocation(
                new WorldReference(
                        UUID.fromString(result.getString("world_uuid")),
                        result.getString("world_name")),
                new Position(
                        result.getDouble("x"),
                        result.getDouble("y"),
                        result.getDouble("z"),
                        result.getFloat("yaw"),
                        result.getFloat("pitch")));
    }

    private static void upsertCourse(final Connection connection, final Course course)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_COURSE)) {
            int index = 1;
            statement.setString(index++, course.id().toString());
            statement.setString(index++, course.name());
            statement.setString(index++, course.normalizedName());
            statement.setString(index++, course.world().uuid().toString());
            statement.setString(index++, course.world().name());
            index = bindStart(statement, index, course.start());
            index = bindFinish(statement, index, course.finish());
            statement.setDouble(index++, course.failHeight());
            statement.setString(index++, course.settings().failBehavior().name());
            statement.setInt(index++, booleanValue(course.settings().fallRecoveryEnabled()));
            statement.setInt(index++, booleanValue(course.settings().resetTimerOnFail()));
            statement.setString(index++, course.settings().teleportBehavior().name());
            statement.setInt(
                    index++, booleanValue(course.settings().checkpointParticlesEnabled()));
            statement.setInt(index++, booleanValue(course.settings().checkpointSoundsEnabled()));
            statement.setInt(index++, booleanValue(course.settings().integrityEnabled()));
            statement.setLong(index++, course.createdAt().toEpochMilli());
            statement.setLong(index, course.updatedAt().toEpochMilli());
            statement.executeUpdate();
        }
    }

    private static int bindStart(
            final PreparedStatement statement,
            final int initialIndex,
            final Optional<TriggerPoint> start) throws SQLException {
        int index = initialIndex;
        if (start.isEmpty()) {
            for (int count = 0; count < 8; count++) {
                statement.setNull(index++, count < 3 ? Types.INTEGER : Types.REAL);
            }
            return index;
        }

        final TriggerPoint point = start.orElseThrow();
        statement.setInt(index++, point.trigger().x());
        statement.setInt(index++, point.trigger().y());
        statement.setInt(index++, point.trigger().z());
        statement.setDouble(index++, point.returnPosition().x());
        statement.setDouble(index++, point.returnPosition().y());
        statement.setDouble(index++, point.returnPosition().z());
        statement.setFloat(index++, point.returnPosition().yaw());
        statement.setFloat(index++, point.returnPosition().pitch());
        return index;
    }

    private static int bindFinish(
            final PreparedStatement statement,
            final int initialIndex,
            final Optional<BlockPosition> finish) throws SQLException {
        int index = initialIndex;
        if (finish.isEmpty()) {
            for (int count = 0; count < 3; count++) {
                statement.setNull(index++, Types.INTEGER);
            }
            return index;
        }
        final BlockPosition position = finish.orElseThrow();
        statement.setInt(index++, position.x());
        statement.setInt(index++, position.y());
        statement.setInt(index++, position.z());
        return index;
    }

    private static void replaceCheckpoints(
            final Connection connection,
            final Course course) throws SQLException {
        try (PreparedStatement delete = connection.prepareStatement(DELETE_CHECKPOINTS)) {
            delete.setString(1, course.id().toString());
            delete.executeUpdate();
        }

        if (course.checkpoints().isEmpty()) {
            return;
        }
        try (PreparedStatement insert = connection.prepareStatement(INSERT_CHECKPOINT)) {
            for (final Checkpoint checkpoint : course.checkpoints()) {
                insert.setString(1, checkpoint.id().toString());
                insert.setString(2, checkpoint.courseId().toString());
                insert.setInt(3, checkpoint.order());
                insert.setInt(4, checkpoint.point().trigger().x());
                insert.setInt(5, checkpoint.point().trigger().y());
                insert.setInt(6, checkpoint.point().trigger().z());
                insert.setDouble(7, checkpoint.point().returnPosition().x());
                insert.setDouble(8, checkpoint.point().returnPosition().y());
                insert.setDouble(9, checkpoint.point().returnPosition().z());
                insert.setFloat(10, checkpoint.point().returnPosition().yaw());
                insert.setFloat(11, checkpoint.point().returnPosition().pitch());
                insert.addBatch();
            }
            insert.executeBatch();
        }
    }

    private static void replaceLeaderboard(
            final Connection connection,
            final Course course) throws SQLException {
        if (course.leaderboard().isEmpty()) {
            try (PreparedStatement delete = connection.prepareStatement(DELETE_LEADERBOARD)) {
                delete.setString(1, course.id().toString());
                delete.executeUpdate();
            }
            return;
        }

        final LeaderboardLocation location = course.leaderboard().orElseThrow();
        try (PreparedStatement statement = connection.prepareStatement(UPSERT_LEADERBOARD)) {
            statement.setString(1, course.id().toString());
            statement.setString(2, location.world().uuid().toString());
            statement.setString(3, location.world().name());
            statement.setDouble(4, location.position().x());
            statement.setDouble(5, location.position().y());
            statement.setDouble(6, location.position().z());
            statement.setFloat(7, location.position().yaw());
            statement.setFloat(8, location.position().pitch());
            statement.executeUpdate();
        }
    }

    private static boolean readBoolean(final ResultSet result, final String column)
            throws SQLException {
        return result.getInt(column) != 0;
    }

    private static int booleanValue(final boolean value) {
        return value ? 1 : 0;
    }

    private static void ensureAllNull(final ResultSet result, final String... columns)
            throws SQLException {
        for (final String column : columns) {
            if (result.getObject(column) != null) {
                throw new DatabaseException("Partially populated optional course location");
            }
        }
    }

    private static void ensureAllPresent(final ResultSet result, final String... columns)
            throws SQLException {
        for (final String column : columns) {
            if (result.getObject(column) == null) {
                throw new DatabaseException("Partially populated optional course location");
            }
        }
    }

    private record CourseRow(
            UUID id,
            String name,
            String normalizedName,
            WorldReference world,
            Optional<TriggerPoint> start,
            Optional<BlockPosition> finish,
            double failHeight,
            CourseSettings settings,
            Instant createdAt,
            Instant updatedAt) {

        Course toCourse(
                final List<Checkpoint> checkpoints,
                final Optional<LeaderboardLocation> leaderboard) {
            return new Course(
                    this.id,
                    this.name,
                    this.normalizedName,
                    this.world,
                    this.start,
                    this.finish,
                    checkpoints,
                    leaderboard,
                    this.failHeight,
                    this.settings,
                    this.createdAt,
                    this.updatedAt);
        }
    }
}

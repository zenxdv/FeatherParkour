package dev.featherparkour.course;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Complete immutable course definition loaded from or written to SQLite. */
public record Course(
        UUID id,
        String name,
        String normalizedName,
        WorldReference world,
        Optional<TriggerPoint> start,
        Optional<BlockPosition> finish,
        List<Checkpoint> checkpoints,
        Optional<LeaderboardLocation> leaderboard,
        double failHeight,
        CourseSettings settings,
        Instant createdAt,
        Instant updatedAt) {

    private static final int MAX_NAME_LENGTH = 64;

    public Course {
        Objects.requireNonNull(id, "id");
        name = requireName(name);
        normalizedName = requireNormalizedName(name, normalizedName);
        Objects.requireNonNull(world, "world");
        start = Objects.requireNonNull(start, "start");
        finish = Objects.requireNonNull(finish, "finish");
        checkpoints = List.copyOf(Objects.requireNonNull(checkpoints, "checkpoints"));
        leaderboard = Objects.requireNonNull(leaderboard, "leaderboard");
        settings = Objects.requireNonNull(settings, "settings");
        createdAt = Objects.requireNonNull(createdAt, "createdAt");
        updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");

        if (!Double.isFinite(failHeight)) {
            throw new IllegalArgumentException("failHeight must be finite");
        }
        if (updatedAt.isBefore(createdAt)) {
            throw new IllegalArgumentException("updatedAt must not be before createdAt");
        }

        validateCheckpoints(id, checkpoints);
        validateTriggerUniqueness(start, finish, checkpoints);
    }

    /** Creates a new incomplete course with no triggers or leaderboard. */
    public static Course create(
            final String name,
            final WorldReference world,
            final double failHeight,
            final CourseSettings settings,
            final Instant now) {
        return new Course(
                UUID.randomUUID(),
                name,
                normalizeName(name),
                world,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                Optional.empty(),
                failHeight,
                settings,
                now,
                now);
    }

    /** Returns the stable case-insensitive database key for a course name. */
    public static String normalizeName(final String name) {
        return requireName(name).toLowerCase(Locale.ROOT);
    }

    /** Returns whether this course has the minimum locations required to be started. */
    public boolean isRunnable() {
        return this.start.isPresent() && this.finish.isPresent();
    }

    /** Returns a copy with a new registered start trigger. */
    public Course withStart(final TriggerPoint point, final Instant now) {
        return copy(
                Optional.of(Objects.requireNonNull(point, "point")),
                this.finish,
                this.checkpoints,
                this.leaderboard,
                this.failHeight,
                this.settings,
                now);
    }

    /** Returns a copy with a new registered finish trigger. */
    public Course withFinish(final BlockPosition position, final Instant now) {
        return copy(
                this.start,
                Optional.of(Objects.requireNonNull(position, "position")),
                this.checkpoints,
                this.leaderboard,
                this.failHeight,
                this.settings,
                now);
    }

    /** Returns a copy with one checkpoint appended to the course order. */
    public Course addCheckpoint(final TriggerPoint point, final Instant now) {
        final List<Checkpoint> updated = new ArrayList<>(this.checkpoints);
        updated.add(new Checkpoint(
                UUID.randomUUID(),
                this.id,
                updated.size() + 1,
                Objects.requireNonNull(point, "point")));
        return copy(
                this.start,
                this.finish,
                updated,
                this.leaderboard,
                this.failHeight,
                this.settings,
                now);
    }

    /** Returns a copy without the final checkpoint in the ordered list. */
    public Course removeLastCheckpoint(final Instant now) {
        if (this.checkpoints.isEmpty()) {
            throw new IllegalStateException("Course has no checkpoints to remove");
        }
        final List<Checkpoint> updated = new ArrayList<>(this.checkpoints);
        updated.removeLast();
        return copy(
                this.start,
                this.finish,
                updated,
                this.leaderboard,
                this.failHeight,
                this.settings,
                now);
    }

    /** Returns a copy with a leaderboard location. */
    public Course withLeaderboard(
            final LeaderboardLocation location,
            final Instant now) {
        return copy(
                this.start,
                this.finish,
                this.checkpoints,
                Optional.of(Objects.requireNonNull(location, "location")),
                this.failHeight,
                this.settings,
                now);
    }

    /** Returns a copy without a leaderboard location. */
    public Course withoutLeaderboard(final Instant now) {
        return copy(
                this.start,
                this.finish,
                this.checkpoints,
                Optional.empty(),
                this.failHeight,
                this.settings,
                now);
    }

    /** Returns a copy with a different failure Y level. */
    public Course withFailHeight(final double height, final Instant now) {
        return copy(
                this.start,
                this.finish,
                this.checkpoints,
                this.leaderboard,
                height,
                this.settings,
                now);
    }

    /** Returns a copy with different per-course behavior settings. */
    public Course withSettings(final CourseSettings newSettings, final Instant now) {
        return copy(
                this.start,
                this.finish,
                this.checkpoints,
                this.leaderboard,
                this.failHeight,
                Objects.requireNonNull(newSettings, "newSettings"),
                now);
    }

    private Course copy(
            final Optional<TriggerPoint> newStart,
            final Optional<BlockPosition> newFinish,
            final List<Checkpoint> newCheckpoints,
            final Optional<LeaderboardLocation> newLeaderboard,
            final double newFailHeight,
            final CourseSettings newSettings,
            final Instant now) {
        return new Course(
                this.id,
                this.name,
                this.normalizedName,
                this.world,
                newStart,
                newFinish,
                newCheckpoints,
                newLeaderboard,
                newFailHeight,
                newSettings,
                this.createdAt,
                Objects.requireNonNull(now, "now"));
    }

    private static String requireName(final String name) {
        Objects.requireNonNull(name, "name");
        final String trimmed = name.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Course name must not be blank");
        }
        if (trimmed.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException(
                    "Course name must not exceed " + MAX_NAME_LENGTH + " characters");
        }
        return trimmed;
    }

    private static String requireNormalizedName(
            final String courseName,
            final String normalizedName) {
        Objects.requireNonNull(normalizedName, "normalizedName");
        final String expected = normalizeName(courseName);
        if (!expected.equals(normalizedName)) {
            throw new IllegalArgumentException(
                    "normalizedName must equal the normalized course name");
        }
        return normalizedName;
    }

    private static void validateCheckpoints(
            final UUID courseId,
            final List<Checkpoint> checkpoints) {
        final Set<UUID> checkpointIds = new HashSet<>();
        for (int index = 0; index < checkpoints.size(); index++) {
            final Checkpoint checkpoint = checkpoints.get(index);
            if (!courseId.equals(checkpoint.courseId())) {
                throw new IllegalArgumentException("Checkpoint belongs to another course");
            }
            if (checkpoint.order() != index + 1) {
                throw new IllegalArgumentException(
                        "Checkpoint order must be contiguous and start at 1");
            }
            if (!checkpointIds.add(checkpoint.id())) {
                throw new IllegalArgumentException("Duplicate checkpoint id");
            }
        }
    }

    private static void validateTriggerUniqueness(
            final Optional<TriggerPoint> start,
            final Optional<BlockPosition> finish,
            final List<Checkpoint> checkpoints) {
        final Set<BlockPosition> triggers = new HashSet<>();
        start.ifPresent(point -> addUnique(triggers, point.trigger()));
        finish.ifPresent(point -> addUnique(triggers, point));
        for (final Checkpoint checkpoint : checkpoints) {
            addUnique(triggers, checkpoint.point().trigger());
        }
    }

    private static void addUnique(
            final Set<BlockPosition> triggers,
            final BlockPosition position) {
        if (!triggers.add(position)) {
            throw new IllegalArgumentException("Course trigger locations must be unique");
        }
    }
}

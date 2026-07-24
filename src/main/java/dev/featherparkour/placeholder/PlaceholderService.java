package dev.featherparkour.placeholder;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.presentation.TimeFormatter;
import dev.featherparkour.record.LeaderboardService;
import dev.featherparkour.record.PlayerRecord;
import dev.featherparkour.run.ActiveRun;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Maintains thread-safe snapshots used by synchronous PlaceholderAPI requests. */
public final class PlaceholderService implements AutoCloseable {
    private static final String EMPTY = "-";

    private final LeaderboardService leaderboards;
    private final ConfigManager configManager;
    private final TimeFormatter timeFormatter;
    private final Logger logger;
    private final Map<UUID, RunSnapshot> runs = new ConcurrentHashMap<>();

    public PlaceholderService(
            final LeaderboardService leaderboards,
            final ConfigManager configManager,
            final TimeFormatter timeFormatter,
            final Logger logger) {
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.timeFormatter = Objects.requireNonNull(timeFormatter, "timeFormatter");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Publishes an active run and asynchronously warms its personal statistics. */
    public void started(final ActiveRun run) {
        Objects.requireNonNull(run, "run");
        this.runs.put(run.playerId(), RunSnapshot.from(run));
        this.leaderboards.warmPlayer(run.course().id(), run.playerId())
                .exceptionally(failure -> {
                    this.logger.log(Level.FINE, "Could not warm parkour placeholders", failure);
                    return null;
                });
    }

    /** Refreshes checkpoint progress for an active placeholder context. */
    public void progressed(final ActiveRun run) {
        Objects.requireNonNull(run, "run");
        this.runs.computeIfPresent(
                run.playerId(),
                (ignored, current) -> current.withProgress(run.completedCheckpoints()));
    }

    /** Removes one player's active placeholder context. */
    public void ended(final UUID playerId) {
        this.runs.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    /** Removes all active contexts tied to a changed or deleted course. */
    public void removeCourse(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        this.runs.entrySet().removeIf(entry -> entry.getValue().courseId().equals(courseId));
    }

    /** Returns the active course placeholder value. */
    public String course(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        return run == null ? EMPTY : run.courseName();
    }

    /** Returns the live elapsed-time placeholder value. */
    public String time(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        return run == null ? EMPTY : format(elapsedMillis(run));
    }

    /** Returns live elapsed milliseconds or -1 when inactive. */
    public String timeMillis(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        return run == null ? "-1" : Long.toString(elapsedMillis(run));
    }

    /** Returns the cached active-course personal best placeholder value. */
    public String best(final UUID playerId) {
        final Optional<PlayerRecord> best = bestRecord(playerId);
        return best.isEmpty() ? EMPTY : format(best.orElseThrow().bestTimeMillis());
    }

    /** Returns cached personal-best milliseconds or -1 when unavailable. */
    public String bestMillis(final UUID playerId) {
        final Optional<PlayerRecord> best = bestRecord(playerId);
        return best.isEmpty() ? "-1" : Long.toString(best.orElseThrow().bestTimeMillis());
    }

    /** Returns the cached active-course rank placeholder value. */
    public String rank(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        if (run == null) {
            return EMPTY;
        }
        final OptionalInt rank = this.leaderboards.cachedRank(run.courseId(), playerId);
        return rank.isPresent() ? Integer.toString(rank.getAsInt()) : EMPTY;
    }

    /** Returns the completed checkpoint count. */
    public String checkpoint(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        return run == null ? EMPTY : Integer.toString(run.completedCheckpoints());
    }

    /** Returns the total checkpoint count. */
    public String checkpoints(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        return run == null ? EMPTY : Integer.toString(run.totalCheckpoints());
    }

    /** Returns a stable active/idle state placeholder. */
    public String status(final UUID playerId) {
        return this.runs.containsKey(playerId) ? "active" : "idle";
    }

    @Override
    public void close() {
        this.runs.clear();
    }

    private Optional<PlayerRecord> bestRecord(final UUID playerId) {
        final RunSnapshot run = this.runs.get(playerId);
        return run == null
                ? Optional.empty()
                : this.leaderboards.cachedBest(run.courseId(), playerId);
    }

    private long elapsedMillis(final RunSnapshot run) {
        final long elapsedNanos = Math.max(0L, System.nanoTime() - run.startedAtNanos());
        return elapsedNanos / 1_000_000L;
    }

    private String format(final long milliseconds) {
        return this.timeFormatter.format(
                milliseconds,
                this.configManager.snapshot().pluginConfig().timeFormat());
    }

    private record RunSnapshot(
            UUID courseId,
            String courseName,
            long startedAtNanos,
            int completedCheckpoints,
            int totalCheckpoints) {
        private RunSnapshot {
            Objects.requireNonNull(courseId, "courseId");
            Objects.requireNonNull(courseName, "courseName");
        }

        private static RunSnapshot from(final ActiveRun run) {
            return new RunSnapshot(
                    run.course().id(),
                    run.course().name(),
                    run.startedAtNanos(),
                    run.completedCheckpoints(),
                    run.course().checkpoints().size());
        }

        private RunSnapshot withProgress(final int progress) {
            return new RunSnapshot(
                    this.courseId,
                    this.courseName,
                    this.startedAtNanos,
                    progress,
                    this.totalCheckpoints);
        }
    }
}

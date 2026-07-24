package dev.featherparkour.run;

import dev.featherparkour.bootstrap.MainThreadExecutor;
import dev.featherparkour.course.Course;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Owns every active attempt and performs all run-state transitions on the main thread. */
public final class PlayerRunManager {
    private final MainThreadExecutor mainThread;
    private final TimerManager timers;
    private final RunActivityListener activityListener;
    private final Map<UUID, ActiveRun> activeRuns = new LinkedHashMap<>();

    public PlayerRunManager(
            final MainThreadExecutor mainThread,
            final TimerManager timers,
            final RunActivityListener activityListener) {
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
        this.timers = Objects.requireNonNull(timers, "timers");
        this.activityListener = Objects.requireNonNull(activityListener, "activityListener");
    }

    /** Starts or replaces a player's active attempt. */
    public ActiveRun start(final UUID playerId, final Course course) {
        requireMainThread();
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(course, "course");
        if (!course.isRunnable()) {
            throw new IllegalArgumentException("Course is not runnable");
        }

        final int previousCount = this.activeRuns.size();
        final ActiveRun run = new ActiveRun(playerId, course, this.timers.start());
        this.activeRuns.put(playerId, run);
        notifyIfCountChanged(previousCount);
        return run;
    }

    /** Returns a player's active run. */
    public Optional<ActiveRun> find(final UUID playerId) {
        requireMainThread();
        return Optional.ofNullable(this.activeRuns.get(Objects.requireNonNull(playerId, "playerId")));
    }

    /** Returns whether a player currently has an active attempt. */
    public boolean hasActiveRun(final UUID playerId) {
        requireMainThread();
        return this.activeRuns.containsKey(Objects.requireNonNull(playerId, "playerId"));
    }

    /** Attempts to advance an ordered checkpoint. */
    public CheckpointProgress checkpoint(
            final UUID playerId,
            final UUID courseId,
            final int checkpointOrder) {
        requireMainThread();
        final ActiveRun run = this.activeRuns.get(Objects.requireNonNull(playerId, "playerId"));
        if (run == null) {
            return CheckpointProgress.NO_ACTIVE_RUN;
        }
        if (!run.course().id().equals(Objects.requireNonNull(courseId, "courseId"))) {
            return CheckpointProgress.WRONG_COURSE;
        }
        return run.reachCheckpoint(checkpointOrder);
    }

    /** Attempts to finish a player's active run. */
    public FinishAttempt finish(final UUID playerId, final UUID courseId) {
        requireMainThread();
        final ActiveRun run = this.activeRuns.get(Objects.requireNonNull(playerId, "playerId"));
        if (run == null) {
            return FinishAttempt.unsuccessful(FinishStatus.NO_ACTIVE_RUN);
        }
        if (!run.course().id().equals(Objects.requireNonNull(courseId, "courseId"))) {
            return FinishAttempt.unsuccessful(FinishStatus.WRONG_COURSE);
        }
        if (!run.allCheckpointsCompleted()) {
            return FinishAttempt.unsuccessful(FinishStatus.CHECKPOINTS_MISSING);
        }

        final long elapsedMillis = this.timers.elapsedMillis(run.startedAtNanos());
        removeInternal(playerId);
        return FinishAttempt.finished(run, elapsedMillis);
    }

    /** Restarts one active attempt and returns it. */
    public Optional<ActiveRun> restart(final UUID playerId) {
        requireMainThread();
        final ActiveRun run = this.activeRuns.get(Objects.requireNonNull(playerId, "playerId"));
        if (run == null) {
            return Optional.empty();
        }
        run.restart(this.timers.start());
        return Optional.of(run);
    }

    /** Resets checkpoint progress while preserving the attempt timer. */
    public Optional<ActiveRun> resetProgress(final UUID playerId) {
        requireMainThread();
        final ActiveRun run = this.activeRuns.get(Objects.requireNonNull(playerId, "playerId"));
        if (run == null) {
            return Optional.empty();
        }
        run.resetProgress();
        return Optional.of(run);
    }

    /** Ends one active attempt. */
    public Optional<ActiveRun> leave(final UUID playerId) {
        requireMainThread();
        return Optional.ofNullable(removeInternal(Objects.requireNonNull(playerId, "playerId")));
    }

    /** Ends all attempts using a course snapshot that was changed or deleted. */
    public List<ActiveRun> leaveCourse(final UUID courseId) {
        requireMainThread();
        Objects.requireNonNull(courseId, "courseId");
        final int previousCount = this.activeRuns.size();
        final List<ActiveRun> removed = this.activeRuns.values().stream()
                .filter(run -> run.course().id().equals(courseId))
                .toList();
        for (final ActiveRun run : removed) {
            this.activeRuns.remove(run.playerId());
        }
        notifyIfCountChanged(previousCount);
        return removed;
    }

    /** Ends every active run, used during plugin shutdown. */
    public List<ActiveRun> clear() {
        requireMainThread();
        final int previousCount = this.activeRuns.size();
        final List<ActiveRun> removed = new ArrayList<>(this.activeRuns.values());
        this.activeRuns.clear();
        notifyIfCountChanged(previousCount);
        return List.copyOf(removed);
    }

    /** Returns an immutable snapshot of all active runs. */
    public List<ActiveRun> activeRuns() {
        requireMainThread();
        return List.copyOf(this.activeRuns.values());
    }

    /** Returns the current active-run count. */
    public int size() {
        requireMainThread();
        return this.activeRuns.size();
    }

    /** Returns the current elapsed time for a run. */
    public long elapsedMillis(final ActiveRun run) {
        requireMainThread();
        return this.timers.elapsedMillis(Objects.requireNonNull(run, "run").startedAtNanos());
    }

    private ActiveRun removeInternal(final UUID playerId) {
        final int previousCount = this.activeRuns.size();
        final ActiveRun removed = this.activeRuns.remove(playerId);
        notifyIfCountChanged(previousCount);
        return removed;
    }

    private void notifyIfCountChanged(final int previousCount) {
        final int currentCount = this.activeRuns.size();
        if (currentCount != previousCount) {
            this.activityListener.activeRunCountChanged(currentCount);
        }
    }

    private void requireMainThread() {
        if (!this.mainThread.isMainThread()) {
            throw new IllegalStateException("PlayerRunManager must be called from the main thread");
        }
    }
}

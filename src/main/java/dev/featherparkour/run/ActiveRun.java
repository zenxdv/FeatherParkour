package dev.featherparkour.run;

import dev.featherparkour.course.Checkpoint;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.TriggerPoint;
import java.util.Objects;
import java.util.UUID;

/** Main-thread-confined mutable state for one active parkour attempt. */
public final class ActiveRun {
    private final UUID playerId;
    private final Course course;

    private long startedAtNanos;
    private int completedCheckpoints;
    private TriggerPoint recoveryPoint;

    ActiveRun(
            final UUID playerId,
            final Course course,
            final long startedAtNanos) {
        this.playerId = Objects.requireNonNull(playerId, "playerId");
        this.course = Objects.requireNonNull(course, "course");
        this.startedAtNanos = startedAtNanos;
        this.recoveryPoint = course.start().orElseThrow(
                () -> new IllegalArgumentException("Active courses require a start point"));
    }

    /** Returns the player UUID owning this attempt. */
    public UUID playerId() {
        return this.playerId;
    }

    /** Returns the immutable course snapshot captured when this attempt started. */
    public Course course() {
        return this.course;
    }

    /** Returns the timer start timestamp. */
    public long startedAtNanos() {
        return this.startedAtNanos;
    }

    /** Returns the number of ordered checkpoints completed. */
    public int completedCheckpoints() {
        return this.completedCheckpoints;
    }

    /** Returns the next checkpoint order expected by the attempt. */
    public int nextCheckpointOrder() {
        return this.completedCheckpoints + 1;
    }

    /** Returns the latest safe recovery point. */
    public TriggerPoint recoveryPoint() {
        return this.recoveryPoint;
    }

    /** Returns whether every configured checkpoint has been completed. */
    public boolean allCheckpointsCompleted() {
        return this.completedCheckpoints == this.course.checkpoints().size();
    }

    /** Advances to an ordered checkpoint when it is the next expected checkpoint. */
    CheckpointProgress reachCheckpoint(final int order) {
        if (order <= this.completedCheckpoints) {
            return CheckpointProgress.ALREADY_REACHED;
        }
        if (order != nextCheckpointOrder()) {
            return CheckpointProgress.OUT_OF_ORDER;
        }

        final Checkpoint checkpoint = this.course.checkpoints().get(order - 1);
        this.completedCheckpoints = order;
        this.recoveryPoint = checkpoint.point();
        return CheckpointProgress.REACHED;
    }

    /** Restarts the timer and checkpoint progress from the course start. */
    void restart(final long nowNanos) {
        this.startedAtNanos = nowNanos;
        resetProgress();
    }

    /** Resets checkpoint progress while preserving the existing timer. */
    void resetProgress() {
        this.completedCheckpoints = 0;
        this.recoveryPoint = this.course.start().orElseThrow();
    }
}

package dev.featherparkour.course;

import java.util.Objects;

/** Immutable per-course behavior settings persisted in SQLite. */
public record CourseSettings(
        boolean fallRecoveryEnabled,
        boolean resetTimerOnFail,
        FailBehavior failBehavior,
        TeleportBehavior teleportBehavior,
        boolean checkpointParticlesEnabled,
        boolean checkpointSoundsEnabled,
        boolean integrityEnabled) {

    public CourseSettings {
        Objects.requireNonNull(failBehavior, "failBehavior");
        Objects.requireNonNull(teleportBehavior, "teleportBehavior");
    }

    public CourseSettings withFallRecoveryEnabled(final boolean enabled) {
        return new CourseSettings(
                enabled,
                this.resetTimerOnFail,
                this.failBehavior,
                this.teleportBehavior,
                this.checkpointParticlesEnabled,
                this.checkpointSoundsEnabled,
                this.integrityEnabled);
    }

    public CourseSettings withResetTimerOnFail(final boolean enabled) {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                enabled,
                this.failBehavior,
                this.teleportBehavior,
                this.checkpointParticlesEnabled,
                this.checkpointSoundsEnabled,
                this.integrityEnabled);
    }

    public CourseSettings withFailBehavior(final FailBehavior behavior) {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                this.resetTimerOnFail,
                Objects.requireNonNull(behavior, "behavior"),
                this.teleportBehavior,
                this.checkpointParticlesEnabled,
                this.checkpointSoundsEnabled,
                this.integrityEnabled);
    }

    public CourseSettings withTeleportBehavior(final TeleportBehavior behavior) {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                this.resetTimerOnFail,
                this.failBehavior,
                Objects.requireNonNull(behavior, "behavior"),
                this.checkpointParticlesEnabled,
                this.checkpointSoundsEnabled,
                this.integrityEnabled);
    }

    public CourseSettings withCheckpointParticlesEnabled(final boolean enabled) {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                this.resetTimerOnFail,
                this.failBehavior,
                this.teleportBehavior,
                enabled,
                this.checkpointSoundsEnabled,
                this.integrityEnabled);
    }

    public CourseSettings withCheckpointSoundsEnabled(final boolean enabled) {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                this.resetTimerOnFail,
                this.failBehavior,
                this.teleportBehavior,
                this.checkpointParticlesEnabled,
                enabled,
                this.integrityEnabled);
    }

    public CourseSettings withIntegrityEnabled(final boolean enabled) {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                this.resetTimerOnFail,
                this.failBehavior,
                this.teleportBehavior,
                this.checkpointParticlesEnabled,
                this.checkpointSoundsEnabled,
                enabled);
    }
}

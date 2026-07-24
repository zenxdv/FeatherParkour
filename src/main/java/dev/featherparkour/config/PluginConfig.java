package dev.featherparkour.config;

import dev.featherparkour.course.CourseSettings;
import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.TeleportBehavior;
import java.util.Objects;

/** Immutable, validated representation of config.yml. */
public record PluginConfig(
        LeaderboardSettings leaderboard,
        double defaultFailOffset,
        boolean fallRecoveryEnabled,
        boolean resetTimerOnFail,
        FailBehavior failBehavior,
        boolean preserveTeleportVelocity,
        IntegritySettings integrity,
        EffectSettings checkpointEffects,
        CosmeticSettings cosmetics,
        String timeFormat) {

    public PluginConfig {
        Objects.requireNonNull(leaderboard, "leaderboard");
        if (!Double.isFinite(defaultFailOffset)
                || defaultFailOffset < 1.0D
                || defaultFailOffset > 1024.0D) {
            throw new IllegalArgumentException(
                    "defaultFailOffset must be finite and between 1 and 1024");
        }
        Objects.requireNonNull(failBehavior, "failBehavior");
        Objects.requireNonNull(integrity, "integrity");
        Objects.requireNonNull(checkpointEffects, "checkpointEffects");
        Objects.requireNonNull(cosmetics, "cosmetics");
        Objects.requireNonNull(timeFormat, "timeFormat");
        if (timeFormat.isBlank()) {
            throw new IllegalArgumentException("timeFormat must not be blank");
        }
    }

    /** Returns the configured number of ranked entries. */
    public int leaderboardSize() {
        return this.leaderboard.size();
    }

    /** Creates the persisted defaults assigned when an administrator creates a course. */
    public CourseSettings defaultCourseSettings() {
        return new CourseSettings(
                this.fallRecoveryEnabled,
                this.resetTimerOnFail,
                this.failBehavior,
                this.preserveTeleportVelocity
                        ? TeleportBehavior.PRESERVE_VELOCITY
                        : TeleportBehavior.RESET_VELOCITY,
                this.checkpointEffects.particlesEnabled(),
                this.checkpointEffects.soundEnabled(),
                this.integrity.enabled());
    }
}

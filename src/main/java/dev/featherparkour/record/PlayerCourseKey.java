package dev.featherparkour.record;

import java.util.Objects;
import java.util.UUID;

/** Stable cache key for one player's statistics on one course. */
public record PlayerCourseKey(UUID courseId, UUID playerId) {
    public PlayerCourseKey {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(playerId, "playerId");
    }
}

package dev.featherparkour.course;

import java.util.Objects;
import java.util.UUID;

/** One ordered checkpoint belonging to a course. */
public record Checkpoint(UUID id, UUID courseId, int order, TriggerPoint point) {
    public Checkpoint {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(point, "point");
        if (order < 1) {
            throw new IllegalArgumentException("Checkpoint order must be at least 1");
        }
    }
}

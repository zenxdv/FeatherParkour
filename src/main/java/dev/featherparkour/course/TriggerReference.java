package dev.featherparkour.course;

import java.util.Objects;
import java.util.UUID;

/** Immutable lookup result stored by the global trigger index. */
public record TriggerReference(UUID courseId, TriggerType type, int checkpointOrder) {
    public TriggerReference {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(type, "type");
        if (type == TriggerType.CHECKPOINT && checkpointOrder < 1) {
            throw new IllegalArgumentException("Checkpoint triggers require a positive order");
        }
        if (type != TriggerType.CHECKPOINT && checkpointOrder != 0) {
            throw new IllegalArgumentException("Only checkpoint triggers may have an order");
        }
    }

    /** Creates a start trigger reference. */
    public static TriggerReference start(final UUID courseId) {
        return new TriggerReference(courseId, TriggerType.START, 0);
    }

    /** Creates a finish trigger reference. */
    public static TriggerReference finish(final UUID courseId) {
        return new TriggerReference(courseId, TriggerType.FINISH, 0);
    }

    /** Creates an ordered checkpoint trigger reference. */
    public static TriggerReference checkpoint(final UUID courseId, final int order) {
        return new TriggerReference(courseId, TriggerType.CHECKPOINT, order);
    }
}

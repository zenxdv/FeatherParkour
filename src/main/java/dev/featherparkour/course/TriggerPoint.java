package dev.featherparkour.course;

import java.util.Objects;

/** Couples an exact trigger block with the precise location used for recovery. */
public record TriggerPoint(BlockPosition trigger, Position returnPosition) {
    public TriggerPoint {
        Objects.requireNonNull(trigger, "trigger");
        Objects.requireNonNull(returnPosition, "returnPosition");
    }
}

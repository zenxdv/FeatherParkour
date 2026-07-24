package dev.featherparkour.course;

import java.util.Objects;

/** Raised when two course actions attempt to own the same exact block location. */
public final class TriggerConflictException extends IllegalArgumentException {
    private static final long serialVersionUID = 1L;

    private final transient BlockKey block;
    private final transient TriggerReference existing;
    private final transient TriggerReference conflicting;

    public TriggerConflictException(
            final BlockKey block,
            final TriggerReference existing,
            final TriggerReference conflicting) {
        super("Trigger block is already registered by another course action");
        this.block = Objects.requireNonNull(block, "block");
        this.existing = Objects.requireNonNull(existing, "existing");
        this.conflicting = Objects.requireNonNull(conflicting, "conflicting");
    }

    public BlockKey block() {
        return this.block;
    }

    public TriggerReference existing() {
        return this.existing;
    }

    public TriggerReference conflicting() {
        return this.conflicting;
    }
}

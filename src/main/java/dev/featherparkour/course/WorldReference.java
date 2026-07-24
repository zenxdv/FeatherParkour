package dev.featherparkour.course;

import java.util.Objects;
import java.util.UUID;

/** Immutable world identity safe to persist and use away from the Paper main thread. */
public record WorldReference(UUID uuid, String name) {
    public WorldReference {
        Objects.requireNonNull(uuid, "uuid");
        name = requireNonBlank(name, "name");
    }

    private static String requireNonBlank(final String value, final String field) {
        Objects.requireNonNull(value, field);
        if (value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        return value;
    }
}

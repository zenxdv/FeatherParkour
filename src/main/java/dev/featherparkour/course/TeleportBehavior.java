package dev.featherparkour.course;

import java.util.Locale;
import java.util.Objects;

/** Controls how movement velocity is handled by FeatherParkour recovery teleports. */
public enum TeleportBehavior {
    RESET_VELOCITY,
    PRESERVE_VELOCITY;

    /** Parses a human-friendly configuration or database value. */
    public static TeleportBehavior parse(final String value) {
        Objects.requireNonNull(value, "value");
        return valueOf(value.trim().replace('-', '_').toUpperCase(Locale.ROOT));
    }
}

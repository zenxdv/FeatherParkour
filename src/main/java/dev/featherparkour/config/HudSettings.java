package dev.featherparkour.config;

import java.util.Objects;

/** Immutable action-bar timer presentation settings. */
public record HudSettings(
        boolean enabled,
        int updateIntervalTicks,
        boolean clearOnEnd,
        String actionBarFormat) {

    public HudSettings {
        if (updateIntervalTicks < 1 || updateIntervalTicks > 100) {
            throw new IllegalArgumentException(
                    "updateIntervalTicks must be between 1 and 100");
        }
        Objects.requireNonNull(actionBarFormat, "actionBarFormat");
        if (actionBarFormat.isBlank()) {
            throw new IllegalArgumentException("actionBarFormat must not be blank");
        }
    }
}

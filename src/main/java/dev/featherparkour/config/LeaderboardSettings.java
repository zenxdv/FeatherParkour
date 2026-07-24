package dev.featherparkour.config;

import java.util.Objects;

/** Immutable leaderboard and hologram presentation settings. */
public record LeaderboardSettings(
        int size,
        boolean hologramsEnabled,
        String hologramTitle,
        String hologramEntry,
        String hologramEmpty,
        boolean textShadow,
        boolean seeThrough) {

    public LeaderboardSettings {
        if (size < 1 || size > 100) {
            throw new IllegalArgumentException("leaderboard size must be between 1 and 100");
        }
        hologramTitle = requireTemplate(hologramTitle, "hologramTitle");
        hologramEntry = requireTemplate(hologramEntry, "hologramEntry");
        hologramEmpty = requireTemplate(hologramEmpty, "hologramEmpty");
    }

    private static String requireTemplate(final String value, final String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}

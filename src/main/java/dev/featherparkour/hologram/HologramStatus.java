package dev.featherparkour.hologram;

import java.util.Objects;

/** Immutable hologram integration diagnostics. */
public record HologramStatus(
        String provider,
        String adapter,
        int configuredLeaderboards,
        int renderedHolograms,
        String lastFailure) {

    public HologramStatus {
        provider = require(provider, "provider");
        adapter = require(adapter, "adapter");
        lastFailure = Objects.requireNonNull(lastFailure, "lastFailure");
        if (configuredLeaderboards < 0 || renderedHolograms < 0) {
            throw new IllegalArgumentException("hologram counts must not be negative");
        }
    }

    private static String require(final String value, final String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}

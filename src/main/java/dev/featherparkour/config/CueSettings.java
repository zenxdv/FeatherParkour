package dev.featherparkour.config;

import java.util.Objects;

/** Configurable sound, particle, title, and subtitle cue. */
public record CueSettings(
        boolean enabled,
        boolean soundEnabled,
        String soundType,
        float soundVolume,
        float soundPitch,
        boolean particlesEnabled,
        String particleType,
        int particleCount,
        boolean titleEnabled,
        String title,
        String subtitle,
        int fadeInTicks,
        int stayTicks,
        int fadeOutTicks) {

    public CueSettings {
        soundType = requireNonBlank(soundType, "soundType");
        particleType = requireNonBlank(particleType, "particleType");
        title = Objects.requireNonNull(title, "title");
        subtitle = Objects.requireNonNull(subtitle, "subtitle");
        if (!Float.isFinite(soundVolume) || soundVolume < 0.0F) {
            throw new IllegalArgumentException("soundVolume must be finite and non-negative");
        }
        if (!Float.isFinite(soundPitch) || soundPitch < 0.0F || soundPitch > 2.0F) {
            throw new IllegalArgumentException("soundPitch must be between 0.0 and 2.0");
        }
        if (particleCount < 0 || particleCount > 1_000) {
            throw new IllegalArgumentException("particleCount must be between 0 and 1000");
        }
        if (fadeInTicks < 0 || stayTicks < 0 || fadeOutTicks < 0) {
            throw new IllegalArgumentException("title timings must not be negative");
        }
    }

    private static String requireNonBlank(final String value, final String name) {
        Objects.requireNonNull(value, name);
        if (value.isBlank()) {
            throw new IllegalArgumentException(name + " must not be blank");
        }
        return value;
    }
}

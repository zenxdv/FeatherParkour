package dev.featherparkour.config;

import java.util.Objects;

/** Immutable checkpoint particle and sound settings. */
public record EffectSettings(
        boolean particlesEnabled,
        String particleType,
        int particleCount,
        boolean soundEnabled,
        String soundType,
        float soundVolume,
        float soundPitch) {

    public EffectSettings {
        particleType = requireNonBlank(particleType, "particleType");
        soundType = requireNonBlank(soundType, "soundType");

        if (particleCount < 0 || particleCount > 1_000) {
            throw new IllegalArgumentException("particleCount must be between 0 and 1000");
        }
        if (!Float.isFinite(soundVolume) || soundVolume < 0.0F) {
            throw new IllegalArgumentException("soundVolume must be finite and non-negative");
        }
        if (!Float.isFinite(soundPitch) || soundPitch < 0.0F || soundPitch > 2.0F) {
            throw new IllegalArgumentException("soundPitch must be between 0.0 and 2.0");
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

package dev.featherparkour.run;

import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;

/** Resolves configurable registry keys and reports invalid values once. */
final class EffectResolver {
    private final Logger logger;
    private final Set<String> warnedValues = new HashSet<>();

    EffectResolver(final Logger logger) {
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    Particle particle(final String value) {
        final NamespacedKey key = parseKey(value);
        final Particle direct = key == null ? null : Registry.PARTICLE_TYPE.get(key);
        if (direct != null) {
            return direct;
        }
        final String expected = alias(value);
        for (final Particle candidate : Registry.PARTICLE_TYPE) {
            final NamespacedKey candidateKey = Registry.PARTICLE_TYPE.getKey(candidate);
            if (candidateKey != null && alias(candidateKey.getKey()).equals(expected)) {
                return candidate;
            }
        }
        warnOnce("particle:" + value, "Unknown configured particle: " + value);
        return null;
    }

    Sound sound(final String value) {
        final NamespacedKey key = parseKey(value);
        final Sound direct = key == null ? null : Registry.SOUND_EVENT.get(key);
        if (direct != null) {
            return direct;
        }
        final String expected = alias(value);
        for (final Sound candidate : Registry.SOUND_EVENT) {
            final NamespacedKey candidateKey = Registry.SOUND_EVENT.getKey(candidate);
            if (candidateKey != null && alias(candidateKey.getKey()).equals(expected)) {
                return candidate;
            }
        }
        warnOnce("sound:" + value, "Unknown configured sound: " + value);
        return null;
    }

    void warnOnce(final String key, final String message) {
        if (this.warnedValues.add(key)) {
            this.logger.warning(message);
        }
    }

    private static NamespacedKey parseKey(final String value) {
        final String normalized = Objects.requireNonNull(value, "value")
                .trim()
                .toLowerCase(Locale.ROOT);
        return NamespacedKey.fromString(
                normalized.contains(":") ? normalized : "minecraft:" + normalized);
    }

    private static String alias(final String value) {
        final String normalized = value.toLowerCase(Locale.ROOT);
        final int separator = normalized.indexOf(':');
        final String path = separator >= 0 ? normalized.substring(separator + 1) : normalized;
        return path.replace('.', '_').replace('-', '_');
    }
}

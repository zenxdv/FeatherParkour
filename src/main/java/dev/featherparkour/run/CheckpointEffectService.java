package dev.featherparkour.run;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.EffectSettings;
import dev.featherparkour.course.CourseSettings;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.logging.Logger;
import org.bukkit.Location;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Registry;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Plays optional checkpoint effects without affecting player state. */
public final class CheckpointEffectService {
    private final ConfigManager configManager;
    private final Logger logger;
    private final Set<String> warnedValues = new HashSet<>();

    public CheckpointEffectService(
            final ConfigManager configManager,
            final Logger logger) {
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Plays the currently configured effects allowed by the course settings. */
    public void play(final Player player, final ActiveRun run) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(run, "run");
        final EffectSettings effects = this.configManager.snapshot()
                .pluginConfig()
                .checkpointEffects();
        final CourseSettings courseSettings = run.course().settings();

        if (effects.particlesEnabled() && courseSettings.checkpointParticlesEnabled()) {
            final Particle particle = resolveParticle(effects.particleType());
            if (particle != null && particle.getDataType() == Void.class) {
                final Location location = player.getLocation().add(0.0D, 0.35D, 0.0D);
                player.spawnParticle(
                        particle,
                        location,
                        effects.particleCount(),
                        0.25D,
                        0.25D,
                        0.25D,
                        0.0D);
            } else if (particle != null) {
                warnOnce(
                        "particle-data:" + effects.particleType(),
                        "Checkpoint particle requires unsupported data: "
                                + effects.particleType());
            }
        }

        if (effects.soundEnabled() && courseSettings.checkpointSoundsEnabled()) {
            final Sound sound = resolveSound(effects.soundType());
            if (sound != null) {
                player.playSound(
                        player.getLocation(),
                        sound,
                        effects.soundVolume(),
                        effects.soundPitch());
            }
        }
    }

    private Particle resolveParticle(final String value) {
        final NamespacedKey key = parseKey(value);
        final Particle direct = key == null ? null : Registry.PARTICLE_TYPE.get(key);
        if (direct != null) {
            return direct;
        }
        final String alias = alias(value);
        for (final Particle candidate : Registry.PARTICLE_TYPE) {
            final NamespacedKey candidateKey = Registry.PARTICLE_TYPE.getKey(candidate);
            if (candidateKey != null && alias(candidateKey.getKey()).equals(alias)) {
                return candidate;
            }
        }
        warnOnce("particle:" + value, "Unknown checkpoint particle: " + value);
        return null;
    }

    private Sound resolveSound(final String value) {
        final NamespacedKey key = parseKey(value);
        final Sound direct = key == null ? null : Registry.SOUND_EVENT.get(key);
        if (direct != null) {
            return direct;
        }
        final String alias = alias(value);
        for (final Sound candidate : Registry.SOUND_EVENT) {
            final NamespacedKey candidateKey = Registry.SOUND_EVENT.getKey(candidate);
            if (candidateKey != null && alias(candidateKey.getKey()).equals(alias)) {
                return candidate;
            }
        }
        warnOnce("sound:" + value, "Unknown checkpoint sound: " + value);
        return null;
    }

    private void warnOnce(final String key, final String message) {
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
        final int namespaceSeparator = normalized.indexOf(':');
        final String path = namespaceSeparator >= 0
                ? normalized.substring(namespaceSeparator + 1)
                : normalized;
        return path.replace('.', '_').replace('-', '_');
    }
}

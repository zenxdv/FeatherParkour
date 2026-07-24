package dev.featherparkour.run;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.CueSettings;
import java.time.Duration;
import java.util.Objects;
import java.util.logging.Logger;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.TagResolver;
import net.kyori.adventure.title.Title;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;

/** Plays optional cosmetic cues without changing player survival state. */
public final class RunCueService {
    /** Supported cue moments. */
    public enum Cue {
        START,
        FINISH,
        FAIL
    }

    private final ConfigManager configManager;
    private final MiniMessage miniMessage;
    private final EffectResolver resolver;

    public RunCueService(
            final ConfigManager configManager,
            final MiniMessage miniMessage,
            final Logger logger) {
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
        this.resolver = new EffectResolver(Objects.requireNonNull(logger, "logger"));
    }

    /** Plays the configured cue for one run transition. */
    public void play(
            final Player player,
            final Cue cue,
            final TagResolver... resolvers) {
        Objects.requireNonNull(player, "player");
        final CueSettings settings = settings(Objects.requireNonNull(cue, "cue"));
        if (!settings.enabled()) {
            return;
        }
        if (settings.soundEnabled()) {
            final Sound sound = this.resolver.sound(settings.soundType());
            if (sound != null) {
                player.playSound(
                        player.getLocation(),
                        sound,
                        settings.soundVolume(),
                        settings.soundPitch());
            }
        }
        if (settings.particlesEnabled()) {
            final Particle particle = this.resolver.particle(settings.particleType());
            if (particle != null && particle.getDataType() == Void.class) {
                final Location location = player.getLocation().add(0.0D, 0.4D, 0.0D);
                player.spawnParticle(
                        particle,
                        location,
                        settings.particleCount(),
                        0.35D,
                        0.35D,
                        0.35D,
                        0.01D);
            } else if (particle != null) {
                this.resolver.warnOnce(
                        "particle-data:" + settings.particleType(),
                        "Configured cue particle requires unsupported data: "
                                + settings.particleType());
            }
        }
        if (settings.titleEnabled()) {
            final Title.Times times = Title.Times.times(
                    ticks(settings.fadeInTicks()),
                    ticks(settings.stayTicks()),
                    ticks(settings.fadeOutTicks()));
            player.showTitle(Title.title(
                    this.miniMessage.deserialize(settings.title(), resolvers),
                    this.miniMessage.deserialize(settings.subtitle(), resolvers),
                    times));
        }
    }

    private CueSettings settings(final Cue cue) {
        return switch (cue) {
            case START -> this.configManager.snapshot().pluginConfig().cosmetics().start();
            case FINISH -> this.configManager.snapshot().pluginConfig().cosmetics().finish();
            case FAIL -> this.configManager.snapshot().pluginConfig().cosmetics().fail();
        };
    }

    private static Duration ticks(final int ticks) {
        return Duration.ofMillis(ticks * 50L);
    }
}

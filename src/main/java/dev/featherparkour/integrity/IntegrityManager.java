package dev.featherparkour.integrity;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.IntegritySettings;
import dev.featherparkour.course.Course;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.run.ActiveRun;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Conservative, active-attempt-only integrity checks that never cancel normal gameplay. */
public final class IntegrityManager {
    private final ConfigManager configManager;
    private final MessageService messages;
    private final Map<UUID, Integer> movementStrikes = new ConcurrentHashMap<>();

    public IntegrityManager(
            final ConfigManager configManager,
            final MessageService messages) {
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    /** Evaluates whether a player may begin a ranked attempt in their current state. */
    public Optional<IntegrityReason> start(final Player player, final Course course) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(course, "course");
        return enabled(course) ? state(player, settings()) : Optional.empty();
    }

    /** Evaluates a movement sample and returns a high-confidence violation when present. */
    public Optional<IntegrityReason> movement(
            final Player player,
            final ActiveRun run,
            final Location from,
            final Location to) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(run, "run");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (!enabled(run.course())) {
            return Optional.empty();
        }

        final IntegritySettings settings = settings();
        final Optional<IntegrityReason> stateViolation = state(player, settings);
        if (stateViolation.isPresent()) {
            return stateViolation;
        }
        if (!Objects.equals(from.getWorld(), to.getWorld())) {
            return Optional.empty();
        }

        final double maximum = settings.maximumMoveDistance();
        if (from.distanceSquared(to) <= maximum * maximum) {
            this.movementStrikes.remove(player.getUniqueId());
            return Optional.empty();
        }
        final int strikes = this.movementStrikes.merge(player.getUniqueId(), 1, Integer::sum);
        if (strikes >= settings.movementStrikes()) {
            return Optional.of(IntegrityReason.IMPOSSIBLE_MOVEMENT);
        }
        return Optional.empty();
    }

    /** Evaluates a gamemode change during an active attempt. */
    public Optional<IntegrityReason> gameMode(
            final ActiveRun run,
            final GameMode gameMode) {
        if (!enabled(run.course()) || !settings().cancelCreativeOrSpectator()) {
            return Optional.empty();
        }
        if (gameMode == GameMode.CREATIVE) {
            return Optional.of(IntegrityReason.CREATIVE_MODE);
        }
        if (gameMode == GameMode.SPECTATOR) {
            return Optional.of(IntegrityReason.SPECTATOR_MODE);
        }
        return Optional.empty();
    }

    /** Evaluates enabling flight during an active attempt. */
    public Optional<IntegrityReason> flight(final ActiveRun run, final boolean flying) {
        return enabled(run.course()) && settings().cancelFlight() && flying
                ? Optional.of(IntegrityReason.FLIGHT)
                : Optional.empty();
    }

    /** Evaluates an external teleport during an active attempt. */
    public Optional<IntegrityReason> externalTeleport(final ActiveRun run) {
        return enabled(run.course()) && settings().cancelExternalTeleport()
                ? Optional.of(IntegrityReason.EXTERNAL_TELEPORT)
                : Optional.empty();
    }

    /** Clears transient integrity state after an attempt ends. */
    public void clear(final UUID playerId) {
        this.movementStrikes.remove(Objects.requireNonNull(playerId, "playerId"));
    }

    /** Notifies staff without exposing or changing normal player movement. */
    public void notifyStaff(
            final Player player,
            final Course course,
            final IntegrityReason reason) {
        if (!settings().notifyStaff()) {
            return;
        }
        for (final Player staff : player.getServer().getOnlinePlayers()) {
            if (staff.hasPermission("featherparkour.notify")) {
                this.messages.send(
                        staff,
                        "integrity.staff-notification",
                        Placeholder.unparsed("player", player.getName()),
                        Placeholder.unparsed("course", course.name()),
                        Placeholder.unparsed("reason", reason.key()));
            }
        }
    }

    private Optional<IntegrityReason> state(
            final Player player,
            final IntegritySettings settings) {
        if (settings.cancelCreativeOrSpectator()) {
            if (player.getGameMode() == GameMode.CREATIVE) {
                return Optional.of(IntegrityReason.CREATIVE_MODE);
            }
            if (player.getGameMode() == GameMode.SPECTATOR) {
                return Optional.of(IntegrityReason.SPECTATOR_MODE);
            }
        }
        if (settings.cancelFlight() && player.isFlying()) {
            return Optional.of(IntegrityReason.FLIGHT);
        }
        if (settings.cancelVehicle() && player.isInsideVehicle()) {
            return Optional.of(IntegrityReason.VEHICLE);
        }
        if (settings.cancelElytra() && player.isGliding()) {
            return Optional.of(IntegrityReason.ELYTRA);
        }
        return Optional.empty();
    }

    private boolean enabled(final Course course) {
        return course.settings().integrityEnabled() && settings().enabled();
    }

    private IntegritySettings settings() {
        return this.configManager.snapshot().pluginConfig().integrity();
    }
}

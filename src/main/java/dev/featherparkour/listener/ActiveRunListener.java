package dev.featherparkour.listener;

import dev.featherparkour.integrity.TeleportTracker;
import dev.featherparkour.run.ParkourController;
import dev.featherparkour.run.PlayerRunManager;
import java.util.Objects;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerChangedWorldEvent;
import org.bukkit.event.player.PlayerGameModeChangeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.event.player.PlayerToggleFlightEvent;

/** Active-only listener for fall recovery, integrity, and run lifecycle cleanup. */
public final class ActiveRunListener implements Listener {
    private final ParkourController controller;
    private final PlayerRunManager runs;
    private final TeleportTracker teleportTracker;

    public ActiveRunListener(
            final ParkourController controller,
            final PlayerRunManager runs,
            final TeleportTracker teleportTracker) {
        this.controller = Objects.requireNonNull(controller, "controller");
        this.runs = Objects.requireNonNull(runs, "runs");
        this.teleportTracker = Objects.requireNonNull(teleportTracker, "teleportTracker");
    }

    /** Checks integrity and failure height only for active players. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onMove(final PlayerMoveEvent event) {
        final Player player = event.getPlayer();
        if (!this.runs.hasActiveRun(player.getUniqueId())) {
            return;
        }
        final Location destination = event.getTo();
        if (destination != null) {
            this.controller.handleMovement(player, event.getFrom(), destination);
        }
    }

    /** Invalidates an attempt after switching to a disallowed gamemode. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onGameMode(final PlayerGameModeChangeEvent event) {
        if (this.runs.hasActiveRun(event.getPlayer().getUniqueId())) {
            this.controller.handleGameModeChange(event.getPlayer(), event.getNewGameMode());
        }
    }

    /** Invalidates an attempt after flight is enabled without cancelling flight itself. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onFlight(final PlayerToggleFlightEvent event) {
        if (this.runs.hasActiveRun(event.getPlayer().getUniqueId())) {
            this.controller.handleFlightToggle(event.getPlayer(), event.isFlying());
        }
    }

    /** Ends an attempt after an external teleport while allowing the teleport to proceed. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onTeleport(final PlayerTeleportEvent event) {
        final Player player = event.getPlayer();
        if (this.teleportTracker.consumeInternal(player.getUniqueId())) {
            return;
        }
        if (this.runs.hasActiveRun(player.getUniqueId())) {
            this.controller.handleExternalTeleport(player);
        }
    }

    /** Removes transient run state when a player disconnects. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(final PlayerQuitEvent event) {
        this.controller.handleQuit(event.getPlayer());
    }

    /** Ends an attempt after a normal world change without cancelling it. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onWorldChange(final PlayerChangedWorldEvent event) {
        this.controller.cancelForWorldChange(event.getPlayer());
    }

    /** Ends an attempt on death without altering normal death behavior. */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onDeath(final PlayerDeathEvent event) {
        this.controller.handleDeath(event.getEntity());
    }
}

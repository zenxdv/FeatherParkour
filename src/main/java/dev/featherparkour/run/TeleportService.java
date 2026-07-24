package dev.featherparkour.run;

import dev.featherparkour.course.Course;
import dev.featherparkour.course.Position;
import dev.featherparkour.course.TeleportBehavior;
import dev.featherparkour.integrity.TeleportTracker;
import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.util.Vector;

/** Performs only the position and velocity changes required for parkour recovery. */
public final class TeleportService {
    private final TeleportTracker tracker;

    public TeleportService(final TeleportTracker tracker) {
        this.tracker = Objects.requireNonNull(tracker, "tracker");
    }

    /** Teleports a player to a persisted course position. */
    public boolean teleport(
            final Player player,
            final Course course,
            final Position position) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(course, "course");
        Objects.requireNonNull(position, "position");

        final World world = Bukkit.getWorld(course.world().uuid());
        if (world == null) {
            return false;
        }

        final Vector originalVelocity = player.getVelocity().clone();
        final Location destination = new Location(
                world,
                position.x(),
                position.y(),
                position.z(),
                position.yaw(),
                position.pitch());
        this.tracker.markInternal(player.getUniqueId());
        final boolean teleported = player.teleport(
                destination,
                PlayerTeleportEvent.TeleportCause.PLUGIN);
        if (!teleported) {
            this.tracker.clear(player.getUniqueId());
            return false;
        }

        player.setFallDistance(0.0F);
        if (course.settings().teleportBehavior() == TeleportBehavior.PRESERVE_VELOCITY) {
            player.setVelocity(originalVelocity);
        } else {
            player.setVelocity(new Vector());
        }
        return true;
    }
}

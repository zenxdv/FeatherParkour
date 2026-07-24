package dev.featherparkour.listener;

import dev.featherparkour.course.BlockKey;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.run.ParkourController;
import java.util.Objects;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;

/** Performs one exact trigger-index lookup for physical player interactions. */
public final class TriggerListener implements Listener {
    private final CourseManager courses;
    private final ParkourController controller;

    public TriggerListener(
            final CourseManager courses,
            final ParkourController controller) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.controller = Objects.requireNonNull(controller, "controller");
    }

    /** Handles registered pressure plates without cancelling vanilla or redstone behavior. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPhysicalInteraction(final PlayerInteractEvent event) {
        if (event.getAction() != Action.PHYSICAL) {
            return;
        }
        final Block block = event.getClickedBlock();
        if (block == null) {
            return;
        }

        final BlockKey key = new BlockKey(
                block.getWorld().getUID(),
                block.getX(),
                block.getY(),
                block.getZ());
        this.courses.triggerIndex().find(key).ifPresent(reference ->
                this.controller.handleTrigger(event.getPlayer(), reference));
    }
}

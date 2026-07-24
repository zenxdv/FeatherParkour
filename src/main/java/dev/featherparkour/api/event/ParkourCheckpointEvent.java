package dev.featherparkour.api.event;

import dev.featherparkour.api.model.CourseView;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired before an ordered checkpoint is accepted. */
public final class ParkourCheckpointEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final CourseView course;
    private final int checkpoint;
    private final int total;
    private boolean cancelled;

    public ParkourCheckpointEvent(
            final Player player,
            final CourseView course,
            final int checkpoint,
            final int total) {
        super(player);
        this.course = Objects.requireNonNull(course, "course");
        this.checkpoint = checkpoint;
        this.total = total;
    }

    public CourseView course() {
        return this.course;
    }

    public int checkpoint() {
        return this.checkpoint;
    }

    public int total() {
        return this.total;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public void setCancelled(final boolean cancelled) {
        this.cancelled = cancelled;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

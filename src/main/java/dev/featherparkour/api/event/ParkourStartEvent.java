package dev.featherparkour.api.event;

import dev.featherparkour.api.model.CourseView;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired before a player starts a course. */
public final class ParkourStartEvent extends PlayerEvent implements Cancellable {
    private static final HandlerList HANDLERS = new HandlerList();
    private final CourseView course;
    private boolean cancelled;

    public ParkourStartEvent(final Player player, final CourseView course) {
        super(player);
        this.course = Objects.requireNonNull(course, "course");
    }

    public CourseView course() {
        return this.course;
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

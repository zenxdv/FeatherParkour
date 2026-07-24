package dev.featherparkour.api.event;

import dev.featherparkour.api.model.CourseView;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired when a valid attempt reaches the finish. */
public final class ParkourFinishEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final CourseView course;
    private final long elapsedMillis;

    public ParkourFinishEvent(
            final Player player,
            final CourseView course,
            final long elapsedMillis) {
        super(player);
        this.course = Objects.requireNonNull(course, "course");
        this.elapsedMillis = elapsedMillis;
    }

    public CourseView course() {
        return this.course;
    }

    public long elapsedMillis() {
        return this.elapsedMillis;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

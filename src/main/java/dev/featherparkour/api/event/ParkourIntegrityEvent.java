package dev.featherparkour.api.event;

import dev.featherparkour.api.model.CourseView;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired when an active attempt is ended by the integrity system. */
public final class ParkourIntegrityEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final CourseView course;
    private final String reason;

    public ParkourIntegrityEvent(
            final Player player,
            final CourseView course,
            final String reason) {
        super(player);
        this.course = Objects.requireNonNull(course, "course");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    public CourseView course() {
        return this.course;
    }

    public String reason() {
        return this.reason;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

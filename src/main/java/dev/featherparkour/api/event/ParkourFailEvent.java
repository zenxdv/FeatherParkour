package dev.featherparkour.api.event;

import dev.featherparkour.api.model.CourseView;
import java.util.Objects;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired whenever fall handling is applied to an active run. */
public final class ParkourFailEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final CourseView course;
    private final boolean recovered;
    private final boolean timerReset;

    public ParkourFailEvent(
            final Player player,
            final CourseView course,
            final boolean recovered,
            final boolean timerReset) {
        super(player);
        this.course = Objects.requireNonNull(course, "course");
        this.recovered = recovered;
        this.timerReset = timerReset;
    }

    public CourseView course() {
        return this.course;
    }

    public boolean recovered() {
        return this.recovered;
    }

    public boolean timerReset() {
        return this.timerReset;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

package dev.featherparkour.api.event;

import dev.featherparkour.api.model.CourseView;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.OptionalLong;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.player.PlayerEvent;

/** Fired after a completion improves a stored personal best. */
public final class ParkourRecordEvent extends PlayerEvent {
    private static final HandlerList HANDLERS = new HandlerList();
    private final CourseView course;
    private final long timeMillis;
    private final OptionalLong previousBestMillis;
    private final OptionalInt rank;

    public ParkourRecordEvent(
            final Player player,
            final CourseView course,
            final long timeMillis,
            final OptionalLong previousBestMillis,
            final OptionalInt rank) {
        super(player);
        this.course = Objects.requireNonNull(course, "course");
        this.timeMillis = timeMillis;
        this.previousBestMillis = Objects.requireNonNull(
                previousBestMillis,
                "previousBestMillis");
        this.rank = Objects.requireNonNull(rank, "rank");
    }

    public CourseView course() {
        return this.course;
    }

    public long timeMillis() {
        return this.timeMillis;
    }

    public OptionalLong previousBestMillis() {
        return this.previousBestMillis;
    }

    public OptionalInt rank() {
        return this.rank;
    }

    @Override
    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

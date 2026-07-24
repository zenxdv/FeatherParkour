package dev.featherparkour.course;

import java.util.Objects;

/** Location where an optional leaderboard hologram should be rendered. */
public record LeaderboardLocation(WorldReference world, Position position) {
    public LeaderboardLocation {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
    }
}

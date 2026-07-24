package dev.featherparkour.record;

import java.util.Objects;

/** One ranked player record returned by a leaderboard query. */
public record LeaderboardEntry(int rank, PlayerRecord record) {
    public LeaderboardEntry {
        if (rank < 1) {
            throw new IllegalArgumentException("rank must be at least 1");
        }
        Objects.requireNonNull(record, "record");
    }
}

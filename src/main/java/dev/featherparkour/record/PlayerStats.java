package dev.featherparkour.record;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/** Cached personal-best and rank data safe for synchronous placeholders. */
public record PlayerStats(Optional<PlayerRecord> best, OptionalInt rank) {
    public PlayerStats {
        best = Objects.requireNonNull(best, "best");
        rank = Objects.requireNonNull(rank, "rank");
    }

    /** Returns an empty statistic snapshot. */
    public static PlayerStats empty() {
        return new PlayerStats(Optional.empty(), OptionalInt.empty());
    }
}

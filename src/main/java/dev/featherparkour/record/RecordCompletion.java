package dev.featherparkour.record;

import java.util.List;
import java.util.Objects;
import java.util.OptionalInt;

/** Complete result after a finish has been persisted and ranking caches refreshed. */
public record RecordCompletion(
        RecordUpdateResult update,
        OptionalInt rank,
        List<LeaderboardEntry> top) {
    public RecordCompletion {
        Objects.requireNonNull(update, "update");
        rank = Objects.requireNonNull(rank, "rank");
        top = List.copyOf(Objects.requireNonNull(top, "top"));
    }
}

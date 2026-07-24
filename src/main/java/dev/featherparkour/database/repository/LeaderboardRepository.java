package dev.featherparkour.database.repository;

import dev.featherparkour.record.LeaderboardEntry;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous read boundary for ranked course records. */
public interface LeaderboardRepository {
    CompletableFuture<List<LeaderboardEntry>> findTop(UUID courseId, int limit);

    CompletableFuture<OptionalInt> findRank(UUID courseId, UUID playerId);
}

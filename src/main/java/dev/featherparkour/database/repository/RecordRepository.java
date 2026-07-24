package dev.featherparkour.database.repository;

import dev.featherparkour.record.PlayerRecord;
import dev.featherparkour.record.RecordUpdateResult;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous write and personal-best lookup boundary for player records. */
public interface RecordRepository {
    CompletableFuture<Optional<PlayerRecord>> find(UUID courseId, UUID playerId);

    CompletableFuture<RecordUpdateResult> saveIfBetter(PlayerRecord candidate);
}

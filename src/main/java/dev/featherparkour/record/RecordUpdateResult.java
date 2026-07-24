package dev.featherparkour.record;

import java.util.Objects;
import java.util.OptionalLong;

/** Result of atomically attempting to store a player's faster personal best. */
public record RecordUpdateResult(
        boolean improved,
        OptionalLong previousBestMillis,
        PlayerRecord storedRecord) {

    public RecordUpdateResult {
        previousBestMillis = Objects.requireNonNull(previousBestMillis, "previousBestMillis");
        Objects.requireNonNull(storedRecord, "storedRecord");
    }
}

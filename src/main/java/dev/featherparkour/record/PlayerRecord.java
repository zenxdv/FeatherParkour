package dev.featherparkour.record;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A player's persisted personal-best time for one course. */
public record PlayerRecord(
        UUID courseId,
        UUID playerId,
        String playerName,
        long bestTimeMillis,
        Instant achievedAt) {

    public PlayerRecord {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(playerName, "playerName");
        Objects.requireNonNull(achievedAt, "achievedAt");
        if (playerName.isBlank()) {
            throw new IllegalArgumentException("playerName must not be blank");
        }
        if (bestTimeMillis < 0L) {
            throw new IllegalArgumentException("bestTimeMillis must be non-negative");
        }
    }
}

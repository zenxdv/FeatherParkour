package dev.featherparkour.integrity;

import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Distinguishes FeatherParkour recovery teleports from external teleports. */
public final class TeleportTracker {
    private final Set<UUID> internalTeleports = ConcurrentHashMap.newKeySet();

    /** Marks the next teleport event for this player as FeatherParkour-owned. */
    public void markInternal(final UUID playerId) {
        this.internalTeleports.add(playerId);
    }

    /** Consumes and returns whether the current teleport was FeatherParkour-owned. */
    public boolean consumeInternal(final UUID playerId) {
        return this.internalTeleports.remove(playerId);
    }

    /** Clears stale state after a failed teleport or run end. */
    public void clear(final UUID playerId) {
        this.internalTeleports.remove(playerId);
    }
}

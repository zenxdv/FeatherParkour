package dev.featherparkour.hologram;

import java.util.UUID;

/** Optional integration boundary for leaderboard hologram plugins. */
public interface HologramProvider extends AutoCloseable {
    /** Returns the provider's user-facing plugin name. */
    String name();

    /** Returns a short API adapter description for diagnostics. */
    default String details() {
        return name();
    }

    /** Creates or updates one FeatherParkour-owned hologram. */
    void createOrUpdate(UUID courseId, HologramRender render);

    /** Removes one FeatherParkour-owned hologram. */
    void remove(UUID courseId);

    /** Removes all provider objects owned by this FeatherParkour instance. */
    @Override
    void close();
}

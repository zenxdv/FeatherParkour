package dev.featherparkour.hologram;

import java.util.UUID;

/** No-op provider used when no supported hologram plugin is installed. */
public final class NoHologramsProvider implements HologramProvider {
    @Override
    public String name() {
        return "None";
    }

    @Override
    public void createOrUpdate(final UUID courseId, final HologramRender render) {
        // Intentionally empty.
    }

    @Override
    public void remove(final UUID courseId) {
        // Intentionally empty.
    }

    @Override
    public void close() {
        // Intentionally empty.
    }
}

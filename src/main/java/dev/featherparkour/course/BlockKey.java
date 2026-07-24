package dev.featherparkour.course;

import java.util.Objects;
import java.util.UUID;

/** Globally unique block key combining world identity and block coordinates. */
public record BlockKey(UUID worldId, int x, int y, int z) {
    public BlockKey {
        Objects.requireNonNull(worldId, "worldId");
    }

    /** Creates a key from a persistent world reference and block position. */
    public static BlockKey of(
            final WorldReference world,
            final BlockPosition position) {
        Objects.requireNonNull(world, "world");
        Objects.requireNonNull(position, "position");
        return new BlockKey(world.uuid(), position.x(), position.y(), position.z());
    }
}

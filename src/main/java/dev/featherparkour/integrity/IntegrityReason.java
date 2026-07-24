package dev.featherparkour.integrity;

/** High-confidence reasons that can invalidate an active parkour attempt. */
public enum IntegrityReason {
    CREATIVE_MODE("creative-mode"),
    SPECTATOR_MODE("spectator-mode"),
    FLIGHT("flight"),
    EXTERNAL_TELEPORT("external-teleport"),
    VEHICLE("vehicle"),
    ELYTRA("elytra"),
    IMPOSSIBLE_MOVEMENT("impossible-movement");

    private final String key;

    IntegrityReason(final String key) {
        this.key = key;
    }

    /** Returns the stable configuration and event key. */
    public String key() {
        return this.key;
    }
}

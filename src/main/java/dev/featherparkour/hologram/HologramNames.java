package dev.featherparkour.hologram;

import java.util.UUID;

/** Generates deterministic provider-safe names for FeatherParkour holograms. */
final class HologramNames {
    private HologramNames() {
    }

    static String forCourse(final UUID courseId) {
        return "featherparkour_" + courseId.toString().replace("-", "");
    }
}

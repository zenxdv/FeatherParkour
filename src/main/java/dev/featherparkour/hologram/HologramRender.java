package dev.featherparkour.hologram;

import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import org.bukkit.Location;

/** Provider-neutral render state for one leaderboard hologram. */
public record HologramRender(
        Location location,
        List<Component> lines,
        boolean textShadow,
        boolean seeThrough) {
    public HologramRender {
        location = Objects.requireNonNull(location, "location").clone();
        lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("lines must not be empty");
        }
    }
}

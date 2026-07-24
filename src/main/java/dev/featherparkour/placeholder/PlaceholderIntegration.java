package dev.featherparkour.placeholder;

import dev.featherparkour.FeatherParkourPlugin;
import java.util.Objects;

/** Conditionally registers the internal PlaceholderAPI expansion. */
public final class PlaceholderIntegration implements AutoCloseable {
    private final FeatherParkourPlugin plugin;
    private final PlaceholderService placeholders;
    private FeatherParkourPlaceholderExpansion expansion;

    public PlaceholderIntegration(
            final FeatherParkourPlugin plugin,
            final PlaceholderService placeholders) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.placeholders = Objects.requireNonNull(placeholders, "placeholders");
    }

    /** Registers the expansion only when PlaceholderAPI is enabled. */
    public boolean initialize() {
        if (!this.plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return false;
        }
        this.expansion = new FeatherParkourPlaceholderExpansion(
                this.plugin,
                this.placeholders);
        return this.expansion.register();
    }

    @Override
    public void close() {
        if (this.expansion != null) {
            this.expansion.unregister();
            this.expansion = null;
        }
    }
}

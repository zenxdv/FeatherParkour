package dev.featherparkour.placeholder;

import dev.featherparkour.FeatherParkourPlugin;
import java.util.Locale;
import java.util.Objects;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.OfflinePlayer;
import org.jetbrains.annotations.NotNull;

/** Built-in PlaceholderAPI expansion for active FeatherParkour attempts. */
public final class FeatherParkourPlaceholderExpansion extends PlaceholderExpansion {
    private final FeatherParkourPlugin plugin;
    private final PlaceholderService placeholders;

    public FeatherParkourPlaceholderExpansion(
            final FeatherParkourPlugin plugin,
            final PlaceholderService placeholders) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.placeholders = Objects.requireNonNull(placeholders, "placeholders");
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", this.plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getIdentifier() {
        return "featherparkour";
    }

    @Override
    public @NotNull String getVersion() {
        return this.plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public String onRequest(
            final OfflinePlayer player,
            final @NotNull String params) {
        if (player == null) {
            return "-";
        }
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "best" -> this.placeholders.best(player.getUniqueId());
            case "rank" -> this.placeholders.rank(player.getUniqueId());
            case "time" -> this.placeholders.time(player.getUniqueId());
            case "course" -> this.placeholders.course(player.getUniqueId());
            case "checkpoint" -> this.placeholders.checkpoint(player.getUniqueId());
            case "checkpoints" -> this.placeholders.checkpoints(player.getUniqueId());
            case "status" -> this.placeholders.status(player.getUniqueId());
            case "best_ms" -> this.placeholders.bestMillis(player.getUniqueId());
            case "time_ms" -> this.placeholders.timeMillis(player.getUniqueId());
            default -> null;
        };
    }
}

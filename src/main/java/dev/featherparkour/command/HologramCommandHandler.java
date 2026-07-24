package dev.featherparkour.command;

import dev.featherparkour.hologram.HologramManager;
import dev.featherparkour.hologram.HologramStatus;
import dev.featherparkour.presentation.MessageService;
import java.util.Objects;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

/** Exposes provider diagnostics and explicit leaderboard rebuild controls. */
public final class HologramCommandHandler {
    private final HologramManager holograms;
    private final MessageService messages;

    public HologramCommandHandler(
            final HologramManager holograms,
            final MessageService messages) {
        this.holograms = Objects.requireNonNull(holograms, "holograms");
        this.messages = Objects.requireNonNull(messages, "messages");
    }

    /** Displays provider, adapter, render counts, and the latest failure. */
    public int status(final CommandSender sender) {
        final HologramStatus status = this.holograms.status();
        this.messages.send(
                sender,
                "command.hologram-status",
                Placeholder.unparsed("provider", status.provider()),
                Placeholder.unparsed("adapter", status.adapter()),
                Placeholder.unparsed(
                        "configured",
                        Integer.toString(status.configuredLeaderboards())),
                Placeholder.unparsed("rendered", Integer.toString(status.renderedHolograms())),
                Placeholder.unparsed("failure", status.lastFailure()));
        return 1;
    }

    /** Refreshes all configured leaderboard holograms. */
    public int refreshAll(final CommandSender sender) {
        this.holograms.refreshAll();
        this.messages.send(sender, "command.hologram-refresh-success");
        return 1;
    }

    /** Refreshes one configured leaderboard hologram. */
    public int refresh(final CommandSender sender, final String courseName) {
        if (!this.holograms.refresh(courseName)) {
            this.messages.send(sender, "command.hologram-refresh-failed");
            return 0;
        }
        this.messages.send(sender, "command.hologram-refresh-success");
        return 1;
    }

    /** Re-detects providers and reconstructs every FeatherParkour hologram. */
    public int rebuild(final CommandSender sender) {
        this.holograms.rebuildProvider();
        this.messages.send(sender, "command.hologram-refresh-success");
        return 1;
    }
}

package dev.featherparkour.run;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.HudSettings;
import dev.featherparkour.presentation.TimeFormatter;
import dev.featherparkour.record.LeaderboardService;
import dev.featherparkour.record.PlayerRecord;
import java.util.Objects;
import java.util.Optional;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

/** Displays one lightweight action-bar timer task while parkour runs are active. */
public final class HudManager implements RunActivityListener, AutoCloseable {
    private final JavaPlugin plugin;
    private final PlayerRunManager runs;
    private final LeaderboardService leaderboards;
    private final ConfigManager configManager;
    private final TimeFormatter timeFormatter;
    private final MiniMessage miniMessage;

    private BukkitTask task;

    public HudManager(
            final JavaPlugin plugin,
            final PlayerRunManager runs,
            final LeaderboardService leaderboards,
            final ConfigManager configManager,
            final TimeFormatter timeFormatter,
            final MiniMessage miniMessage) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.runs = Objects.requireNonNull(runs, "runs");
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.timeFormatter = Objects.requireNonNull(timeFormatter, "timeFormatter");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
    }

    @Override
    public void activeRunCountChanged(final int activeRuns) {
        if (activeRuns > 0) {
            startTask();
        } else {
            stopTask();
        }
    }

    /** Immediately renders the HUD after a run transition. */
    public void showNow(final Player player, final ActiveRun run) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(run, "run");
        final HudSettings settings = settings();
        if (settings.enabled()) {
            player.sendActionBar(render(run));
        }
    }

    /** Clears the action bar when configured. */
    public void clear(final Player player) {
        Objects.requireNonNull(player, "player");
        if (settings().clearOnEnd()) {
            player.sendActionBar(Component.empty());
        }
    }

    /** Applies a reloaded HUD configuration to currently active runs. */
    public void reload() {
        stopTask();
        if (this.runs.size() > 0) {
            startTask();
            renderAll();
        }
    }

    @Override
    public void close() {
        stopTask();
    }

    private void startTask() {
        if (this.task != null || !settings().enabled()) {
            return;
        }
        final int interval = settings().updateIntervalTicks();
        this.task = this.plugin.getServer().getScheduler().runTaskTimer(
                this.plugin,
                this::renderAll,
                0L,
                interval);
    }

    private void stopTask() {
        if (this.task != null) {
            this.task.cancel();
            this.task = null;
        }
    }

    private void renderAll() {
        if (!settings().enabled()) {
            stopTask();
            return;
        }
        for (final ActiveRun run : this.runs.activeRuns()) {
            final Player player = Bukkit.getPlayer(run.playerId());
            if (player != null && player.isOnline()) {
                player.sendActionBar(render(run));
            }
        }
    }

    private Component render(final ActiveRun run) {
        final String time = this.timeFormatter.format(
                this.runs.elapsedMillis(run),
                this.configManager.snapshot().pluginConfig().timeFormat());
        final Optional<PlayerRecord> personalBest = this.leaderboards.cachedBest(
                run.course().id(),
                run.playerId());
        final String best = personalBest
                .map(record -> this.timeFormatter.format(
                        record.bestTimeMillis(),
                        this.configManager.snapshot().pluginConfig().timeFormat()))
                .orElse("-");
        return this.miniMessage.deserialize(
                settings().actionBarFormat(),
                Placeholder.unparsed("course", run.course().name()),
                Placeholder.unparsed("time", time),
                Placeholder.unparsed("best", best),
                Placeholder.unparsed(
                        "checkpoint",
                        Integer.toString(run.completedCheckpoints())),
                Placeholder.unparsed(
                        "checkpoints",
                        Integer.toString(run.course().checkpoints().size())));
    }

    private HudSettings settings() {
        return this.configManager.snapshot().pluginConfig().cosmetics().hud();
    }
}

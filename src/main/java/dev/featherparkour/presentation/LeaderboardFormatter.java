package dev.featherparkour.presentation;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.LeaderboardSettings;
import dev.featherparkour.course.Course;
import dev.featherparkour.record.LeaderboardEntry;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;

/** Renders provider-neutral leaderboard hologram components. */
public final class LeaderboardFormatter {
    private final ConfigManager configManager;
    private final MiniMessage miniMessage;
    private final TimeFormatter timeFormatter;

    public LeaderboardFormatter(
            final ConfigManager configManager,
            final MiniMessage miniMessage,
            final TimeFormatter timeFormatter) {
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
        this.timeFormatter = Objects.requireNonNull(timeFormatter, "timeFormatter");
    }

    /** Formats one course's current ranked entries for a hologram provider. */
    public List<Component> format(
            final Course course,
            final List<LeaderboardEntry> entries) {
        Objects.requireNonNull(course, "course");
        Objects.requireNonNull(entries, "entries");
        final LeaderboardSettings settings = this.configManager
                .snapshot()
                .pluginConfig()
                .leaderboard();
        final List<Component> lines = new ArrayList<>(entries.size() + 1);
        lines.add(this.miniMessage.deserialize(
                settings.hologramTitle(),
                Placeholder.unparsed("course", course.name())));
        if (entries.isEmpty()) {
            lines.add(this.miniMessage.deserialize(settings.hologramEmpty()));
            return List.copyOf(lines);
        }

        final String timeFormat = this.configManager.snapshot().pluginConfig().timeFormat();
        for (final LeaderboardEntry entry : entries) {
            lines.add(this.miniMessage.deserialize(
                    settings.hologramEntry(),
                    Placeholder.unparsed("rank", Integer.toString(entry.rank())),
                    Placeholder.unparsed("player", entry.record().playerName()),
                    Placeholder.unparsed(
                            "time",
                            this.timeFormatter.format(
                                    entry.record().bestTimeMillis(),
                                    timeFormat))));
        }
        return List.copyOf(lines);
    }
}

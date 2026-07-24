package dev.featherparkour.command;

import dev.featherparkour.FeatherParkourPlugin;
import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.presentation.TimeFormatter;
import dev.featherparkour.record.LeaderboardService;
import dev.featherparkour.record.PlayerStats;
import java.util.List;
import java.util.Objects;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/** Implements lightweight course discovery and personal-statistics commands. */
public final class QolCommandHandler {
    private final FeatherParkourPlugin plugin;
    private final CourseManager courses;
    private final LeaderboardService leaderboards;
    private final ConfigManager configManager;
    private final MessageService messages;
    private final TimeFormatter timeFormatter;

    public QolCommandHandler(
            final FeatherParkourPlugin plugin,
            final CourseManager courses,
            final LeaderboardService leaderboards,
            final ConfigManager configManager,
            final MessageService messages,
            final TimeFormatter timeFormatter) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.courses = Objects.requireNonNull(courses, "courses");
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.timeFormatter = Objects.requireNonNull(timeFormatter, "timeFormatter");
    }

    /** Lists all loaded courses. */
    public int list(final CommandSender sender) {
        final List<Course> loaded = this.courses.courses();
        if (loaded.isEmpty()) {
            this.messages.send(sender, "command.course-list-empty");
            return 1;
        }
        this.messages.send(
                sender,
                "command.course-list-header",
                Placeholder.unparsed("count", Integer.toString(loaded.size())));
        for (final Course course : loaded) {
            this.messages.send(
                    sender,
                    "command.course-list-entry",
                    Placeholder.unparsed("course", course.name()),
                    Placeholder.unparsed("world", course.world().name()),
                    Placeholder.unparsed(
                            "checkpoints",
                            Integer.toString(course.checkpoints().size())),
                    Placeholder.unparsed("status", course.isRunnable() ? "ready" : "incomplete"));
        }
        return 1;
    }

    /** Shows an administration-friendly course summary. */
    public int info(final CommandSender sender, final String courseName) {
        final Course course = this.courses.findByName(courseName).orElse(null);
        if (course == null) {
            this.messages.send(
                    sender,
                    "command.course-not-found",
                    Placeholder.unparsed("course", courseName));
            return 0;
        }
        this.messages.send(
                sender,
                "command.course-info-header",
                Placeholder.unparsed("course", course.name()));
        this.messages.send(
                sender,
                "command.course-info-body",
                Placeholder.unparsed("world", course.world().name()),
                Placeholder.unparsed("status", course.isRunnable() ? "ready" : "incomplete"),
                Placeholder.unparsed("start", course.start().isPresent() ? "set" : "missing"),
                Placeholder.unparsed("finish", course.finish().isPresent() ? "set" : "missing"),
                Placeholder.unparsed(
                        "checkpoints",
                        Integer.toString(course.checkpoints().size())),
                Placeholder.unparsed("fail_height", Double.toString(course.failHeight())),
                Placeholder.unparsed(
                        "leaderboard",
                        course.leaderboard().isPresent() ? "set" : "missing"),
                Placeholder.unparsed(
                        "integrity",
                        Boolean.toString(course.settings().integrityEnabled())));
        return 1;
    }

    /** Loads and displays the player's best and rank for one course. */
    public int stats(final CommandSender sender, final String courseName) {
        if (!(sender instanceof Player player)) {
            this.messages.send(sender, "command.players-only");
            return 0;
        }
        final Course course = this.courses.findByName(courseName).orElse(null);
        if (course == null) {
            this.messages.send(
                    sender,
                    "command.course-not-found",
                    Placeholder.unparsed("course", courseName));
            return 0;
        }

        this.leaderboards.warmPlayer(course.id(), player.getUniqueId())
                .whenComplete((stats, failure) -> this.plugin.getServer().getScheduler().runTask(
                        this.plugin,
                        () -> sendStats(player, course, stats, failure)));
        return 1;
    }

    private void sendStats(
            final Player player,
            final Course course,
            final PlayerStats stats,
            final Throwable failure) {
        if (!player.isOnline()) {
            return;
        }
        if (failure != null) {
            this.messages.send(player, "leaderboard.query-failed");
            return;
        }
        final String best = stats.best()
                .map(record -> this.timeFormatter.format(
                        record.bestTimeMillis(),
                        this.configManager.snapshot().pluginConfig().timeFormat()))
                .orElse("-");
        final String rank = stats.rank().isPresent()
                ? Integer.toString(stats.rank().getAsInt())
                : "-";
        this.messages.send(
                player,
                "command.stats-header",
                Placeholder.unparsed("course", course.name()));
        this.messages.send(
                player,
                "command.stats-body",
                Placeholder.unparsed("best", best),
                Placeholder.unparsed("rank", rank));
    }
}

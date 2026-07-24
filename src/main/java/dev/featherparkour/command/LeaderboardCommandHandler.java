package dev.featherparkour.command;

import com.mojang.brigadier.Command;
import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.presentation.TimeFormatter;
import dev.featherparkour.record.LeaderboardEntry;
import dev.featherparkour.record.LeaderboardService;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.command.CommandSender;

/** Handles asynchronous /parkour top output without blocking Paper's main thread. */
public final class LeaderboardCommandHandler {
    private final BooleanSupplier ready;
    private final CourseManager courses;
    private final LeaderboardService leaderboards;
    private final ConfigManager configManager;
    private final MessageService messages;
    private final TimeFormatter timeFormatter;
    private final Logger logger;

    public LeaderboardCommandHandler(
            final BooleanSupplier ready,
            final CourseManager courses,
            final LeaderboardService leaderboards,
            final ConfigManager configManager,
            final MessageService messages,
            final TimeFormatter timeFormatter,
            final Logger logger) {
        this.ready = Objects.requireNonNull(ready, "ready");
        this.courses = Objects.requireNonNull(courses, "courses");
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.timeFormatter = Objects.requireNonNull(timeFormatter, "timeFormatter");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Starts an asynchronous top-times query. */
    public int show(final CommandSender sender, final String courseName) {
        Objects.requireNonNull(sender, "sender");
        Objects.requireNonNull(courseName, "courseName");
        if (!this.ready.getAsBoolean()) {
            this.messages.send(sender, "plugin.not-ready");
            return 0;
        }
        final Optional<Course> found = this.courses.findByName(courseName);
        if (found.isEmpty()) {
            this.messages.send(
                    sender,
                    "command.course-not-found",
                    Placeholder.unparsed("course", courseName));
            return 0;
        }
        final Course course = found.orElseThrow();
        this.leaderboards.top(course.id()).whenComplete((entries, failure) -> {
            if (failure != null) {
                this.logger.log(Level.WARNING, "Could not load parkour leaderboard", failure);
                this.messages.send(sender, "leaderboard.query-failed");
                return;
            }
            sendEntries(sender, course, entries);
        });
        return Command.SINGLE_SUCCESS;
    }

    private void sendEntries(
            final CommandSender sender,
            final Course course,
            final List<LeaderboardEntry> entries) {
        this.messages.send(
                sender,
                "leaderboard.header",
                Placeholder.unparsed("course", course.name()));
        if (entries.isEmpty()) {
            this.messages.send(sender, "leaderboard.empty");
            return;
        }
        final String format = this.configManager.snapshot().pluginConfig().timeFormat();
        for (final LeaderboardEntry entry : entries) {
            this.messages.send(
                    sender,
                    "leaderboard.entry",
                    Placeholder.unparsed("rank", Integer.toString(entry.rank())),
                    Placeholder.unparsed("player", entry.record().playerName()),
                    Placeholder.unparsed(
                            "time",
                            this.timeFormatter.format(
                                    entry.record().bestTimeMillis(),
                                    format)));
        }
    }
}

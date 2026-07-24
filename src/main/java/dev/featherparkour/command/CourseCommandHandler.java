package dev.featherparkour.command;

import com.mojang.brigadier.Command;
import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.PluginConfig;
import dev.featherparkour.course.BlockPosition;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.course.CourseOperationException;
import dev.featherparkour.course.CourseOperationReason;
import dev.featherparkour.course.CourseSettings;
import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.LeaderboardLocation;
import dev.featherparkour.course.Position;
import dev.featherparkour.course.TeleportBehavior;
import dev.featherparkour.course.WorldReference;
import dev.featherparkour.presentation.MessageService;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletionException;
import java.util.function.BooleanSupplier;
import java.util.function.UnaryOperator;
import java.util.logging.Level;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/** Executes course administration commands and reports asynchronous results. */
public final class CourseCommandHandler {
    private final JavaPlugin plugin;
    private final BooleanSupplier ready;
    private final ConfigManager config;
    private final CourseManager courses;
    private final MessageService messages;
    private final AdminBlockSelector selector;

    public CourseCommandHandler(
            final JavaPlugin plugin,
            final BooleanSupplier ready,
            final ConfigManager config,
            final CourseManager courses,
            final MessageService messages,
            final AdminBlockSelector selector) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.ready = Objects.requireNonNull(ready, "ready");
        this.config = Objects.requireNonNull(config, "config");
        this.courses = Objects.requireNonNull(courses, "courses");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.selector = Objects.requireNonNull(selector, "selector");
    }

    public int create(final CommandSender sender, final String name) {
        final Player player = requireReadyPlayer(sender);
        if (player == null) {
            return 0;
        }

        final PluginConfig defaults = this.config.snapshot().pluginConfig();
        final double failHeight = player.getLocation().getY() - defaults.defaultFailOffset();
        final World world = player.getWorld();
        try {
            this.courses.create(
                    name,
                    new WorldReference(world.getUID(), world.getName()),
                    failHeight,
                    defaults.defaultCourseSettings(),
                    Instant.now())
                    .whenComplete((course, failure) -> {
                        if (failure != null) {
                            handleFailure(sender, name, failure);
                            return;
                        }
                        this.messages.send(
                                sender,
                                "command.course-created",
                                Placeholder.unparsed("course", course.name()),
                                Placeholder.unparsed("world", course.world().name()),
                                Placeholder.unparsed(
                                        "fail_height",
                                        formatNumber(course.failHeight())));
                    });
        } catch (IllegalArgumentException exception) {
            this.messages.send(
                    sender,
                    "command.invalid-course-name",
                    Placeholder.unparsed("reason", exception.getMessage()));
            return 0;
        }
        return Command.SINGLE_SUCCESS;
    }

    public int delete(final CommandSender sender, final String name) {
        if (!ensureReady(sender)) {
            return 0;
        }
        this.courses.delete(name).whenComplete((deleted, failure) -> {
            if (failure != null) {
                handleFailure(sender, name, failure);
                return;
            }
            this.messages.send(
                    sender,
                    "command.course-deleted",
                    Placeholder.unparsed("course", displayName(name)));
        });
        return Command.SINGLE_SUCCESS;
    }

    public int setStart(final CommandSender sender, final String name) {
        final Player player = requireReadyPlayer(sender);
        if (player == null) {
            return 0;
        }
        final Course course = requireCourse(sender, name);
        if (course == null || !requireCourseWorld(sender, player, course)) {
            return 0;
        }
        final Optional<AdminBlockSelector.PressurePlateSelection> selected =
                this.selector.select(player);
        if (selected.isEmpty()) {
            this.messages.send(sender, "command.pressure-plate-required");
            return 0;
        }

        final AdminBlockSelector.PressurePlateSelection selection = selected.orElseThrow();
        updateCourse(
                sender,
                name,
                current -> current.withStart(selection.point(), Instant.now()),
                updated -> this.messages.send(
                        sender,
                        "command.start-set",
                        Placeholder.unparsed("course", updated.name()),
                        Placeholder.unparsed(
                                "location",
                                formatBlock(selection.point().trigger()))));
        return Command.SINGLE_SUCCESS;
    }

    public int setFinish(final CommandSender sender, final String name) {
        final Player player = requireReadyPlayer(sender);
        if (player == null) {
            return 0;
        }
        final Course course = requireCourse(sender, name);
        if (course == null || !requireCourseWorld(sender, player, course)) {
            return 0;
        }
        final Optional<AdminBlockSelector.PressurePlateSelection> selected =
                this.selector.select(player);
        if (selected.isEmpty()) {
            this.messages.send(sender, "command.pressure-plate-required");
            return 0;
        }

        final BlockPosition position = selected.orElseThrow().point().trigger();
        updateCourse(
                sender,
                name,
                current -> current.withFinish(position, Instant.now()),
                updated -> this.messages.send(
                        sender,
                        "command.finish-set",
                        Placeholder.unparsed("course", updated.name()),
                        Placeholder.unparsed("location", formatBlock(position))));
        return Command.SINGLE_SUCCESS;
    }

    public int addCheckpoint(final CommandSender sender, final String name) {
        final Player player = requireReadyPlayer(sender);
        if (player == null) {
            return 0;
        }
        final Course course = requireCourse(sender, name);
        if (course == null || !requireCourseWorld(sender, player, course)) {
            return 0;
        }
        final Optional<AdminBlockSelector.PressurePlateSelection> selected =
                this.selector.select(player);
        if (selected.isEmpty()) {
            this.messages.send(sender, "command.pressure-plate-required");
            return 0;
        }

        final AdminBlockSelector.PressurePlateSelection selection = selected.orElseThrow();
        updateCourse(
                sender,
                name,
                current -> current.addCheckpoint(selection.point(), Instant.now()),
                updated -> this.messages.send(
                        sender,
                        "command.checkpoint-added",
                        Placeholder.unparsed("course", updated.name()),
                        Placeholder.unparsed(
                                "checkpoint",
                                Integer.toString(updated.checkpoints().size())),
                        Placeholder.unparsed(
                                "location",
                                formatBlock(selection.point().trigger()))));
        return Command.SINGLE_SUCCESS;
    }

    public int removeCheckpoint(final CommandSender sender, final String name) {
        if (!ensureReady(sender)) {
            return 0;
        }
        final Course course = requireCourse(sender, name);
        if (course == null) {
            return 0;
        }
        if (course.checkpoints().isEmpty()) {
            this.messages.send(
                    sender,
                    "command.no-checkpoints",
                    Placeholder.unparsed("course", course.name()));
            return 0;
        }

        final int removedOrder = course.checkpoints().size();
        updateCourse(
                sender,
                name,
                current -> current.removeLastCheckpoint(Instant.now()),
                updated -> this.messages.send(
                        sender,
                        "command.checkpoint-removed",
                        Placeholder.unparsed("course", updated.name()),
                        Placeholder.unparsed("checkpoint", Integer.toString(removedOrder))));
        return Command.SINGLE_SUCCESS;
    }

    public int createLeaderboard(final CommandSender sender, final String name) {
        final Player player = requireReadyPlayer(sender);
        if (player == null) {
            return 0;
        }
        final Course course = requireCourse(sender, name);
        if (course == null || !requireCourseWorld(sender, player, course)) {
            return 0;
        }

        final Location location = player.getLocation();
        final LeaderboardLocation leaderboard = new LeaderboardLocation(
                new WorldReference(player.getWorld().getUID(), player.getWorld().getName()),
                new Position(
                        location.getX(),
                        location.getY(),
                        location.getZ(),
                        location.getYaw(),
                        location.getPitch()));
        updateCourse(
                sender,
                name,
                current -> current.withLeaderboard(leaderboard, Instant.now()),
                updated -> this.messages.send(
                        sender,
                        "command.leaderboard-created",
                        Placeholder.unparsed("course", updated.name())));
        return Command.SINGLE_SUCCESS;
    }

    public int removeLeaderboard(final CommandSender sender, final String name) {
        if (!ensureReady(sender)) {
            return 0;
        }
        final Course course = requireCourse(sender, name);
        if (course == null) {
            return 0;
        }
        if (course.leaderboard().isEmpty()) {
            this.messages.send(
                    sender,
                    "command.no-leaderboard",
                    Placeholder.unparsed("course", course.name()));
            return 0;
        }

        updateCourse(
                sender,
                name,
                current -> current.withoutLeaderboard(Instant.now()),
                updated -> this.messages.send(
                        sender,
                        "command.leaderboard-removed",
                        Placeholder.unparsed("course", updated.name())));
        return Command.SINGLE_SUCCESS;
    }

    public int setFailHeight(
            final CommandSender sender,
            final String name,
            final double height) {
        return updateSetting(
                sender,
                name,
                "fail-height",
                formatNumber(height),
                course -> course.withFailHeight(height, Instant.now()));
    }

    public int setFallRecovery(
            final CommandSender sender,
            final String name,
            final boolean enabled) {
        return updateBooleanSetting(
                sender,
                name,
                "fall-recovery",
                enabled,
                settings -> settings.withFallRecoveryEnabled(enabled));
    }

    public int setResetTimer(
            final CommandSender sender,
            final String name,
            final boolean enabled) {
        return updateBooleanSetting(
                sender,
                name,
                "reset-timer-on-fail",
                enabled,
                settings -> settings.withResetTimerOnFail(enabled));
    }

    public int setFailBehavior(
            final CommandSender sender,
            final String name,
            final String value) {
        final FailBehavior behavior;
        try {
            behavior = FailBehavior.parse(value);
        } catch (IllegalArgumentException exception) {
            return invalidSettingValue(sender, "fail-behavior", value);
        }
        return updateSetting(
                sender,
                name,
                "fail-behavior",
                enumName(behavior),
                course -> course.withSettings(
                        course.settings().withFailBehavior(behavior),
                        Instant.now()));
    }

    public int setTeleportBehavior(
            final CommandSender sender,
            final String name,
            final String value) {
        final TeleportBehavior behavior;
        try {
            behavior = TeleportBehavior.parse(value);
        } catch (IllegalArgumentException exception) {
            return invalidSettingValue(sender, "teleport-behavior", value);
        }
        return updateSetting(
                sender,
                name,
                "teleport-behavior",
                enumName(behavior),
                course -> course.withSettings(
                        course.settings().withTeleportBehavior(behavior),
                        Instant.now()));
    }

    public int setCheckpointParticles(
            final CommandSender sender,
            final String name,
            final boolean enabled) {
        return updateBooleanSetting(
                sender,
                name,
                "checkpoint-particles",
                enabled,
                settings -> settings.withCheckpointParticlesEnabled(enabled));
    }

    public int setCheckpointSounds(
            final CommandSender sender,
            final String name,
            final boolean enabled) {
        return updateBooleanSetting(
                sender,
                name,
                "checkpoint-sounds",
                enabled,
                settings -> settings.withCheckpointSoundsEnabled(enabled));
    }

    public int setIntegrity(
            final CommandSender sender,
            final String name,
            final boolean enabled) {
        return updateBooleanSetting(
                sender,
                name,
                "integrity",
                enabled,
                settings -> settings.withIntegrityEnabled(enabled));
    }

    private int invalidSettingValue(
            final CommandSender sender,
            final String setting,
            final String value) {
        this.messages.send(
                sender,
                "command.invalid-setting-value",
                Placeholder.unparsed("setting", setting),
                Placeholder.unparsed("value", displayName(value)));
        return 0;
    }

    private int updateBooleanSetting(
            final CommandSender sender,
            final String name,
            final String setting,
            final boolean value,
            final UnaryOperator<CourseSettings> settingsUpdate) {
        return updateSetting(
                sender,
                name,
                setting,
                Boolean.toString(value),
                course -> course.withSettings(
                        settingsUpdate.apply(course.settings()),
                        Instant.now()));
    }

    private int updateSetting(
            final CommandSender sender,
            final String name,
            final String setting,
            final String value,
            final UnaryOperator<Course> update) {
        if (!ensureReady(sender)) {
            return 0;
        }
        if (requireCourse(sender, name) == null) {
            return 0;
        }
        updateCourse(
                sender,
                name,
                update,
                course -> this.messages.send(
                        sender,
                        "command.setting-updated",
                        Placeholder.unparsed("course", course.name()),
                        Placeholder.unparsed("setting", setting),
                        Placeholder.unparsed("value", value)));
        return Command.SINGLE_SUCCESS;
    }

    private void updateCourse(
            final CommandSender sender,
            final String name,
            final UnaryOperator<Course> update,
            final java.util.function.Consumer<Course> success) {
        this.courses.update(name, update).whenComplete((course, failure) -> {
            if (failure != null) {
                handleFailure(sender, name, failure);
                return;
            }
            success.accept(course);
        });
    }

    private boolean ensureReady(final CommandSender sender) {
        if (this.ready.getAsBoolean()) {
            return true;
        }
        this.messages.send(sender, "plugin.not-ready");
        return false;
    }

    private Player requireReadyPlayer(final CommandSender sender) {
        if (!ensureReady(sender)) {
            return null;
        }
        if (sender instanceof Player player) {
            return player;
        }
        this.messages.send(sender, "command.players-only");
        return null;
    }

    private Course requireCourse(final CommandSender sender, final String name) {
        final Optional<Course> course = this.courses.findByName(name);
        if (course.isPresent()) {
            return course.orElseThrow();
        }
        this.messages.send(
                sender,
                "command.course-not-found",
                Placeholder.unparsed("course", displayName(name)));
        return null;
    }

    private boolean requireCourseWorld(
            final CommandSender sender,
            final Player player,
            final Course course) {
        if (course.world().uuid().equals(player.getWorld().getUID())) {
            return true;
        }
        this.messages.send(
                sender,
                "command.wrong-world",
                Placeholder.unparsed("course", course.name()),
                Placeholder.unparsed("world", course.world().name()));
        return false;
    }

    private void handleFailure(
            final CommandSender sender,
            final String courseName,
            final Throwable failure) {
        final Throwable cause = unwrap(failure);
        if (cause instanceof CourseOperationException operation) {
            final CourseOperationReason reason = operation.reason();
            switch (reason) {
                case ALREADY_EXISTS -> this.messages.send(
                        sender,
                        "command.course-exists",
                        Placeholder.unparsed("course", displayName(courseName)));
                case NOT_FOUND -> this.messages.send(
                        sender,
                        "command.course-not-found",
                        Placeholder.unparsed("course", displayName(courseName)));
                case BUSY -> this.messages.send(sender, "command.course-busy");
                case TRIGGER_CONFLICT -> this.messages.send(
                        sender,
                        "command.trigger-conflict");
                case INVALID_COURSE -> this.messages.send(
                        sender,
                        "command.invalid-course-name",
                        Placeholder.unparsed("reason", operation.getMessage()));
                case NOT_INITIALIZED -> this.messages.send(sender, "plugin.not-ready");
            }
            return;
        }

        this.plugin.getLogger().log(Level.SEVERE, "Could not save course change.", cause);
        this.messages.send(sender, "command.course-save-failed");
    }

    private static Throwable unwrap(final Throwable failure) {
        if (failure instanceof CompletionException && failure.getCause() != null) {
            return failure.getCause();
        }
        return failure;
    }

    private static String displayName(final String name) {
        return name == null || name.isBlank() ? "?" : name.trim();
    }

    private static String formatBlock(final BlockPosition position) {
        return position.x() + ", " + position.y() + ", " + position.z();
    }

    private static String formatNumber(final double value) {
        if (value == Math.rint(value)) {
            return Long.toString((long) value);
        }
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static String enumName(final Enum<?> value) {
        return value.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }
}

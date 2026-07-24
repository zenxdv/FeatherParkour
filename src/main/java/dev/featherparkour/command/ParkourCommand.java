package dev.featherparkour.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import dev.featherparkour.FeatherParkourPlugin;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.run.ParkourController;
import io.papermc.paper.command.brigadier.CommandSourceStack;
import io.papermc.paper.command.brigadier.Commands;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import org.bukkit.entity.Player;

/** Builds the native Paper Brigadier command tree for /parkour. */
public final class ParkourCommand {
    private static final String ADMIN_PERMISSION = "featherparkour.admin";
    private static final String USE_PERMISSION = "featherparkour.use";

    private final FeatherParkourPlugin plugin;
    private final MessageService messages;
    private final CourseCommandHandler courses;
    private final LeaderboardCommandHandler leaderboards;
    private final CourseSuggestions suggestions;
    private final ParkourController parkour;
    private final QolCommandHandler qol;
    private final HologramCommandHandler holograms;

    public ParkourCommand(
            final FeatherParkourPlugin plugin,
            final MessageService messages,
            final CourseManager courseManager,
            final CourseCommandHandler courseHandler,
            final LeaderboardCommandHandler leaderboardHandler,
            final ParkourController parkourController,
            final QolCommandHandler qolHandler,
            final HologramCommandHandler hologramHandler) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.courses = Objects.requireNonNull(courseHandler, "courseHandler");
        this.leaderboards = Objects.requireNonNull(
                leaderboardHandler,
                "leaderboardHandler");
        this.parkour = Objects.requireNonNull(parkourController, "parkourController");
        this.qol = Objects.requireNonNull(qolHandler, "qolHandler");
        this.holograms = Objects.requireNonNull(hologramHandler, "hologramHandler");
        this.suggestions = new CourseSuggestions(
                Objects.requireNonNull(courseManager, "courseManager"));
    }

    /** Creates the command root registered through Paper's lifecycle command event. */
    public LiteralArgumentBuilder<CommandSourceStack> create() {
        return Commands.literal("parkour")
                .executes(context -> {
                    this.messages.sendList(context.getSource().getSender(), "command.help");
                    return Command.SINGLE_SUCCESS;
                })
                .then(Commands.literal("help")
                        .executes(context -> {
                            this.messages.sendList(
                                    context.getSource().getSender(),
                                    "command.help");
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(createCourseCommand())
                .then(deleteCourseCommand())
                .then(setStartCommand())
                .then(setFinishCommand())
                .then(checkpointCommand())
                .then(Commands.literal("list")
                        .requires(this::canUse)
                        .executes(context -> this.qol.list(
                                context.getSource().getSender())))
                .then(Commands.literal("info")
                        .requires(this::canUse)
                        .then(existingCourseArgument()
                                .executes(context -> this.qol.info(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))))
                .then(Commands.literal("stats")
                        .requires(this::canUse)
                        .then(existingCourseArgument()
                                .executes(context -> this.qol.stats(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))))
                .then(topCommand())
                .then(leaderboardCommand())
                .then(settingCommand())
                .then(hologramDiagnosticsCommand())
                .then(Commands.literal("restart")
                        .requires(this::canUse)
                        .executes(context -> executePlayer(
                                context.getSource(),
                                this.parkour::restart)))
                .then(Commands.literal("leave")
                        .requires(this::canUse)
                        .executes(context -> executePlayer(
                                context.getSource(),
                                player -> this.parkour.leave(player, true))))
                .then(Commands.literal("reload")
                        .requires(source -> source.getSender().hasPermission(
                                "featherparkour.reload"))
                        .executes(context -> {
                            final boolean success = this.plugin.reloadFeatherParkour();
                            this.messages.send(
                                    context.getSource().getSender(),
                                    success
                                            ? "command.reload-success"
                                            : "command.reload-failed");
                            return success ? Command.SINGLE_SUCCESS : 0;
                        }));
    }

    private LiteralArgumentBuilder<CommandSourceStack> createCourseCommand() {
        return Commands.literal("create")
                .requires(this::isAdmin)
                .then(Commands.argument("course", StringArgumentType.string())
                        .executes(context -> this.courses.create(
                                context.getSource().getSender(),
                                StringArgumentType.getString(context, "course"))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> deleteCourseCommand() {
        return Commands.literal("delete")
                .requires(this::isAdmin)
                .then(existingCourseArgument()
                        .executes(context -> this.courses.delete(
                                context.getSource().getSender(),
                                StringArgumentType.getString(context, "course"))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> setStartCommand() {
        return Commands.literal("setstart")
                .requires(this::isAdmin)
                .then(existingCourseArgument()
                        .executes(context -> this.courses.setStart(
                                context.getSource().getSender(),
                                StringArgumentType.getString(context, "course"))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> setFinishCommand() {
        return Commands.literal("setfinish")
                .requires(this::isAdmin)
                .then(existingCourseArgument()
                        .executes(context -> this.courses.setFinish(
                                context.getSource().getSender(),
                                StringArgumentType.getString(context, "course"))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> checkpointCommand() {
        return Commands.literal("checkpoint")
                .requires(this::isAdmin)
                .then(Commands.literal("add")
                        .then(existingCourseArgument()
                                .executes(context -> this.courses.addCheckpoint(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))))
                .then(Commands.literal("remove")
                        .then(existingCourseArgument()
                                .executes(context -> this.courses.removeCheckpoint(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> topCommand() {
        return Commands.literal("top")
                .requires(this::canUse)
                .then(existingCourseArgument()
                        .executes(context -> this.leaderboards.show(
                                context.getSource().getSender(),
                                StringArgumentType.getString(context, "course"))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> leaderboardCommand() {
        return Commands.literal("leaderboard")
                .requires(this::isAdmin)
                .then(Commands.literal("create")
                        .then(existingCourseArgument()
                                .executes(context -> this.courses.createLeaderboard(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))))
                .then(Commands.literal("remove")
                        .then(existingCourseArgument()
                                .executes(context -> this.courses.removeLeaderboard(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> hologramDiagnosticsCommand() {
        return Commands.literal("hologram")
                .requires(source -> source.getSender().hasPermission(
                        "featherparkour.admin.hologram"))
                .then(Commands.literal("status")
                        .executes(context -> this.holograms.status(
                                context.getSource().getSender())))
                .then(Commands.literal("refresh")
                        .executes(context -> this.holograms.refreshAll(
                                context.getSource().getSender()))
                        .then(existingCourseArgument()
                                .executes(context -> this.holograms.refresh(
                                        context.getSource().getSender(),
                                        StringArgumentType.getString(context, "course")))))
                .then(Commands.literal("rebuild")
                        .executes(context -> this.holograms.rebuild(
                                context.getSource().getSender())));
    }

    private LiteralArgumentBuilder<CommandSourceStack> settingCommand() {
        return Commands.literal("setting")
                .requires(this::isAdmin)
                .then(existingCourseArgument()
                        .then(Commands.literal("fail-height")
                                .then(Commands.argument(
                                                "value",
                                                DoubleArgumentType.doubleArg())
                                        .executes(context -> this.courses.setFailHeight(
                                                context.getSource().getSender(),
                                                StringArgumentType.getString(
                                                        context,
                                                        "course"),
                                                DoubleArgumentType.getDouble(
                                                        context,
                                                        "value")))))
                        .then(booleanSetting(
                                "fall-recovery",
                                (sender, name, value) -> this.courses.setFallRecovery(
                                        sender,
                                        name,
                                        value)))
                        .then(booleanSetting(
                                "reset-timer-on-fail",
                                (sender, name, value) -> this.courses.setResetTimer(
                                        sender,
                                        name,
                                        value)))
                        .then(Commands.literal("fail-behavior")
                                .then(Commands.argument("value", StringArgumentType.word())
                                        .suggests(CourseSuggestions.values(List.of(
                                                "latest-checkpoint",
                                                "course-start",
                                                "end-attempt",
                                                "none")))
                                        .executes(context -> this.courses.setFailBehavior(
                                                context.getSource().getSender(),
                                                StringArgumentType.getString(
                                                        context,
                                                        "course"),
                                                StringArgumentType.getString(
                                                        context,
                                                        "value")))))
                        .then(Commands.literal("teleport-behavior")
                                .then(Commands.argument("value", StringArgumentType.word())
                                        .suggests(CourseSuggestions.values(List.of(
                                                "reset-velocity",
                                                "preserve-velocity")))
                                        .executes(context -> this.courses.setTeleportBehavior(
                                                context.getSource().getSender(),
                                                StringArgumentType.getString(
                                                        context,
                                                        "course"),
                                                StringArgumentType.getString(
                                                        context,
                                                        "value")))))
                        .then(booleanSetting(
                                "checkpoint-particles",
                                (sender, name, value) -> this.courses.setCheckpointParticles(
                                        sender,
                                        name,
                                        value)))
                        .then(booleanSetting(
                                "checkpoint-sounds",
                                (sender, name, value) -> this.courses.setCheckpointSounds(
                                        sender,
                                        name,
                                        value)))
                        .then(booleanSetting(
                                "integrity",
                                (sender, name, value) -> this.courses.setIntegrity(
                                        sender,
                                        name,
                                        value))));
    }

    private LiteralArgumentBuilder<CommandSourceStack> booleanSetting(
            final String name,
            final BooleanSettingExecutor executor) {
        return Commands.literal(name)
                .then(Commands.argument("value", BoolArgumentType.bool())
                        .executes(context -> executor.execute(
                                context.getSource().getSender(),
                                StringArgumentType.getString(context, "course"),
                                BoolArgumentType.getBool(context, "value"))));
    }

    private RequiredArgumentBuilder<CommandSourceStack, String> existingCourseArgument() {
        return Commands.argument("course", StringArgumentType.string())
                .suggests(this.suggestions.courseNames());
    }

    private int executePlayer(
            final CommandSourceStack source,
            final Function<Player, Boolean> action) {
        if (!(source.getSender() instanceof Player player)) {
            this.messages.send(source.getSender(), "command.players-only");
            return 0;
        }
        return action.apply(player) ? Command.SINGLE_SUCCESS : 0;
    }

    private boolean canUse(final CommandSourceStack source) {
        return source.getSender().hasPermission(USE_PERMISSION);
    }

    private boolean isAdmin(final CommandSourceStack source) {
        return source.getSender().hasPermission(ADMIN_PERMISSION);
    }

    @FunctionalInterface
    private interface BooleanSettingExecutor {
        int execute(org.bukkit.command.CommandSender sender, String course, boolean value);
    }
}

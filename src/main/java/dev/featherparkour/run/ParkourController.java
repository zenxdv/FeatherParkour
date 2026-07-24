package dev.featherparkour.run;

import dev.featherparkour.api.event.ParkourCheckpointEvent;
import dev.featherparkour.api.event.ParkourFailEvent;
import dev.featherparkour.api.event.ParkourFinishEvent;
import dev.featherparkour.api.event.ParkourIntegrityEvent;
import dev.featherparkour.api.event.ParkourRecordEvent;
import dev.featherparkour.api.event.ParkourStartEvent;
import dev.featherparkour.api.model.CourseView;
import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseChangeListener;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.TriggerPoint;
import dev.featherparkour.course.TriggerReference;
import dev.featherparkour.integrity.IntegrityManager;
import dev.featherparkour.integrity.IntegrityReason;
import dev.featherparkour.placeholder.PlaceholderService;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.presentation.TimeFormatter;
import dev.featherparkour.record.LeaderboardService;
import dev.featherparkour.record.RecordCompletion;
import dev.featherparkour.record.RecordUpdateResult;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/** Orchestrates Paper-facing course triggers, commands, recovery, records, and messages. */
public final class ParkourController implements CourseChangeListener, AutoCloseable {
    private static final long START_DEBOUNCE_MILLIS = 500L;

    private final BooleanSupplier ready;
    private final CourseManager courses;
    private final PlayerRunManager runs;
    private final LeaderboardService leaderboards;
    private final PlaceholderService placeholders;
    private final ConfigManager configManager;
    private final MessageService messages;
    private final TimeFormatter timeFormatter;
    private final TeleportService teleports;
    private final CheckpointEffectService checkpointEffects;
    private final HudManager hud;
    private final RunCueService cues;
    private final IntegrityManager integrity;
    private final Logger logger;

    public ParkourController(
            final BooleanSupplier ready,
            final CourseManager courses,
            final PlayerRunManager runs,
            final LeaderboardService leaderboards,
            final PlaceholderService placeholders,
            final ConfigManager configManager,
            final MessageService messages,
            final TimeFormatter timeFormatter,
            final TeleportService teleports,
            final CheckpointEffectService checkpointEffects,
            final HudManager hud,
            final RunCueService cues,
            final IntegrityManager integrity,
            final Logger logger) {
        this.ready = Objects.requireNonNull(ready, "ready");
        this.courses = Objects.requireNonNull(courses, "courses");
        this.runs = Objects.requireNonNull(runs, "runs");
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.placeholders = Objects.requireNonNull(placeholders, "placeholders");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.messages = Objects.requireNonNull(messages, "messages");
        this.timeFormatter = Objects.requireNonNull(timeFormatter, "timeFormatter");
        this.teleports = Objects.requireNonNull(teleports, "teleports");
        this.checkpointEffects = Objects.requireNonNull(
                checkpointEffects,
                "checkpointEffects");
        this.hud = Objects.requireNonNull(hud, "hud");
        this.cues = Objects.requireNonNull(cues, "cues");
        this.integrity = Objects.requireNonNull(integrity, "integrity");
        this.logger = Objects.requireNonNull(logger, "logger");
    }

    /** Handles one exact registered pressure-plate activation. */
    public void handleTrigger(final Player player, final TriggerReference trigger) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(trigger, "trigger");
        if (!this.ready.getAsBoolean() || !player.hasPermission("featherparkour.use")) {
            return;
        }

        final Optional<Course> found = this.courses.findById(trigger.courseId());
        if (found.isEmpty()) {
            return;
        }
        final Course course = found.orElseThrow();
        switch (trigger.type()) {
            case START -> start(player, course);
            case CHECKPOINT -> checkpoint(player, course, trigger.checkpointOrder());
            case FINISH -> finish(player, course);
        }
    }

    /** Restarts the caller's active run from the course start. */
    public boolean restart(final Player player) {
        Objects.requireNonNull(player, "player");
        if (!ensureReady(player)) {
            return false;
        }
        final Optional<ActiveRun> restarted = this.runs.restart(player.getUniqueId());
        if (restarted.isEmpty()) {
            this.messages.send(player, "run.not-active");
            return false;
        }

        final ActiveRun run = restarted.orElseThrow();
        final TriggerPoint start = run.course().start().orElseThrow();
        if (!this.teleports.teleport(player, run.course(), start.returnPosition())) {
            this.runs.leave(player.getUniqueId());
            this.placeholders.ended(player.getUniqueId());
            this.integrity.clear(player.getUniqueId());
            this.hud.clear(player);
            this.messages.send(player, "run.teleport-failed");
            return false;
        }
        this.placeholders.started(run);
        this.hud.showNow(player, run);
        this.messages.send(
                player,
                "run.restarted",
                Placeholder.unparsed("course", run.course().name()));
        return true;
    }

    /** Ends the caller's active run without teleporting or modifying survival state. */
    public boolean leave(final Player player, final boolean sendMessage) {
        Objects.requireNonNull(player, "player");
        if (!ensureReady(player)) {
            return false;
        }
        final Optional<ActiveRun> removed = this.runs.leave(player.getUniqueId());
        if (removed.isEmpty()) {
            if (sendMessage) {
                this.messages.send(player, "run.not-active");
            }
            return false;
        }
        this.placeholders.ended(player.getUniqueId());
        this.integrity.clear(player.getUniqueId());
        this.hud.clear(player);
        if (sendMessage) {
            this.messages.send(
                    player,
                    "run.left",
                    Placeholder.unparsed("course", removed.orElseThrow().course().name()));
        }
        return true;
    }

    /** Checks active-only integrity and crossing the configured failure height. */
    public void handleMovement(
            final Player player,
            final Location from,
            final Location destination) {
        Objects.requireNonNull(player, "player");
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(destination, "destination");
        final Optional<ActiveRun> active = this.runs.find(player.getUniqueId());
        if (active.isEmpty()) {
            return;
        }
        final ActiveRun run = active.orElseThrow();
        if (!player.getWorld().getUID().equals(run.course().world().uuid())) {
            cancelForWorldChange(player);
            return;
        }
        final Optional<IntegrityReason> violation = this.integrity.movement(
                player,
                run,
                from,
                destination);
        if (violation.isPresent()) {
            endForIntegrity(player, run, violation.orElseThrow());
            return;
        }
        if (destination.getY() < run.course().failHeight()) {
            fail(player, run);
        }
    }

    /** Evaluates a gamemode change without cancelling the change. */
    public void handleGameModeChange(final Player player, final GameMode gameMode) {
        final Optional<ActiveRun> active = this.runs.find(player.getUniqueId());
        active.ifPresent(run -> this.integrity.gameMode(run, gameMode)
                .ifPresent(reason -> endForIntegrity(player, run, reason)));
    }

    /** Evaluates enabling flight without cancelling flight itself. */
    public void handleFlightToggle(final Player player, final boolean flying) {
        final Optional<ActiveRun> active = this.runs.find(player.getUniqueId());
        active.ifPresent(run -> this.integrity.flight(run, flying)
                .ifPresent(reason -> endForIntegrity(player, run, reason)));
    }

    /** Evaluates an external teleport without interfering with the teleport. */
    public void handleExternalTeleport(final Player player) {
        final Optional<ActiveRun> active = this.runs.find(player.getUniqueId());
        active.ifPresent(run -> this.integrity.externalTeleport(run)
                .ifPresent(reason -> endForIntegrity(player, run, reason)));
    }

    /** Ends a run because the player moved to another world. */
    public void cancelForWorldChange(final Player player) {
        if (this.runs.leave(player.getUniqueId()).isPresent()) {
            this.placeholders.ended(player.getUniqueId());
            this.integrity.clear(player.getUniqueId());
            this.hud.clear(player);
            this.messages.send(player, "run.world-changed");
        }
    }

    /** Ends a run silently when its player quits. */
    public void handleQuit(final Player player) {
        final UUID playerId = Objects.requireNonNull(player, "player").getUniqueId();
        if (this.runs.leave(playerId).isPresent()) {
            this.placeholders.ended(playerId);
            this.integrity.clear(playerId);
            this.hud.clear(player);
        }
    }

    /** Ends a run without changing normal death behavior. */
    public void handleDeath(final Player player) {
        final UUID playerId = Objects.requireNonNull(player, "player").getUniqueId();
        if (this.runs.leave(playerId).isPresent()) {
            this.placeholders.ended(playerId);
            this.integrity.clear(playerId);
            this.hud.clear(player);
            this.messages.send(player, "run.ended-on-death");
        }
    }

    /** Cancels runs whose underlying course was changed or deleted. */
    @Override
    public void courseChanged(final UUID courseId) {
        final List<ActiveRun> removed = this.runs.leaveCourse(courseId);
        this.placeholders.removeCourse(courseId);
        for (final ActiveRun run : removed) {
            final Player player = Bukkit.getPlayer(run.playerId());
            this.integrity.clear(run.playerId());
            if (player != null && player.isOnline()) {
                this.hud.clear(player);
                this.messages.send(player, "run.course-changed");
            }
        }
    }

    /** Clears active attempts during plugin shutdown. */
    @Override
    public void close() {
        for (final ActiveRun run : this.runs.clear()) {
            this.placeholders.ended(run.playerId());
            this.integrity.clear(run.playerId());
            final Player player = Bukkit.getPlayer(run.playerId());
            if (player != null) {
                this.hud.clear(player);
            }
        }
    }

    private boolean ensureReady(final Player player) {
        if (this.ready.getAsBoolean()) {
            return true;
        }
        this.messages.send(player, "plugin.not-ready");
        return false;
    }

    private void start(final Player player, final Course course) {
        if (!course.isRunnable()) {
            this.messages.send(
                    player,
                    "run.course-incomplete",
                    Placeholder.unparsed("course", course.name()));
            return;
        }

        final Optional<ActiveRun> existing = this.runs.find(player.getUniqueId());
        if (existing.isPresent()
                && existing.orElseThrow().course().id().equals(course.id())
                && this.runs.elapsedMillis(existing.orElseThrow()) < START_DEBOUNCE_MILLIS) {
            return;
        }

        final Optional<IntegrityReason> startViolation = this.integrity.start(player, course);
        if (startViolation.isPresent()) {
            this.messages.send(
                    player,
                    "run.integrity-start-blocked",
                    Placeholder.unparsed("reason", startViolation.orElseThrow().key()));
            return;
        }

        final ParkourStartEvent event = new ParkourStartEvent(player, CourseView.from(course));
        Bukkit.getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }

        final ActiveRun run = this.runs.start(player.getUniqueId(), course);
        this.placeholders.started(run);
        this.hud.showNow(player, run);
        this.cues.play(
                player,
                RunCueService.Cue.START,
                Placeholder.unparsed("course", course.name()));
        this.messages.send(
                player,
                "run.started",
                Placeholder.unparsed("course", course.name()),
                Placeholder.unparsed(
                        "checkpoints",
                        Integer.toString(course.checkpoints().size())));
    }

    private void checkpoint(
            final Player player,
            final Course course,
            final int checkpointOrder) {
        final Optional<ActiveRun> active = this.runs.find(player.getUniqueId());
        if (active.isPresent()
                && active.orElseThrow().course().id().equals(course.id())
                && active.orElseThrow().nextCheckpointOrder() == checkpointOrder) {
            final ParkourCheckpointEvent event = new ParkourCheckpointEvent(
                    player,
                    CourseView.from(course),
                    checkpointOrder,
                    course.checkpoints().size());
            Bukkit.getPluginManager().callEvent(event);
            if (event.isCancelled()) {
                return;
            }
        }
        final CheckpointProgress progress = this.runs.checkpoint(
                player.getUniqueId(),
                course.id(),
                checkpointOrder);
        if (progress == CheckpointProgress.REACHED) {
            final ActiveRun run = this.runs.find(player.getUniqueId()).orElseThrow();
            this.checkpointEffects.play(player, run);
            this.placeholders.progressed(run);
            this.hud.showNow(player, run);
            this.messages.send(
                    player,
                    "run.checkpoint",
                    Placeholder.unparsed("checkpoint", Integer.toString(checkpointOrder)),
                    Placeholder.unparsed(
                            "total",
                            Integer.toString(course.checkpoints().size())));
        } else if (progress == CheckpointProgress.OUT_OF_ORDER) {
            final ActiveRun run = this.runs.find(player.getUniqueId()).orElseThrow();
            this.messages.send(
                    player,
                    "run.checkpoint-out-of-order",
                    Placeholder.unparsed(
                            "checkpoint",
                            Integer.toString(run.nextCheckpointOrder())));
        }
    }

    private void finish(final Player player, final Course course) {
        final FinishAttempt result = this.runs.finish(player.getUniqueId(), course.id());
        if (result.status() == FinishStatus.CHECKPOINTS_MISSING) {
            final ActiveRun run = this.runs.find(player.getUniqueId()).orElseThrow();
            final int remaining = course.checkpoints().size() - run.completedCheckpoints();
            this.messages.send(
                    player,
                    "run.finish-missing-checkpoints",
                    Placeholder.unparsed("remaining", Integer.toString(remaining)));
            return;
        }
        if (result.status() != FinishStatus.FINISHED) {
            return;
        }

        this.placeholders.ended(player.getUniqueId());
        this.integrity.clear(player.getUniqueId());
        this.hud.clear(player);
        final String formatted = formatTime(result.elapsedMillis());
        Bukkit.getPluginManager().callEvent(new ParkourFinishEvent(
                player,
                CourseView.from(course),
                result.elapsedMillis()));
        this.cues.play(
                player,
                RunCueService.Cue.FINISH,
                Placeholder.unparsed("course", course.name()),
                Placeholder.unparsed("time", formatted));
        this.messages.send(
                player,
                "run.finished",
                Placeholder.unparsed("course", course.name()),
                Placeholder.unparsed("time", formatted));
        this.leaderboards.recordFinish(
                        course.id(),
                        player.getUniqueId(),
                        player.getName(),
                        result.elapsedMillis())
                .whenComplete((completion, failure) -> {
                    if (failure != null) {
                        this.logger.log(
                                Level.WARNING,
                                "Could not save finish for " + player.getName()
                                        + " on " + course.name(),
                                failure);
                        if (player.isOnline()) {
                            this.messages.send(player, "record.save-failed");
                        }
                        return;
                    }
                    if (player.isOnline()) {
                        if (completion.update().improved()) {
                            Bukkit.getPluginManager().callEvent(new ParkourRecordEvent(
                                    player,
                                    CourseView.from(course),
                                    completion.update().storedRecord().bestTimeMillis(),
                                    completion.update().previousBestMillis(),
                                    completion.rank()));
                        }
                        sendRecordResult(player, completion, result.elapsedMillis());
                    }
                });
    }

    private void sendRecordResult(
            final Player player,
            final RecordCompletion completion,
            final long elapsedMillis) {
        final RecordUpdateResult update = completion.update();
        final String rank = formatRank(completion.rank());
        final String best = formatTime(update.storedRecord().bestTimeMillis());
        if (!update.improved()) {
            this.messages.send(
                    player,
                    "record.unchanged",
                    Placeholder.unparsed("best", best),
                    Placeholder.unparsed(
                            "difference",
                            formatTime(elapsedMillis - update.storedRecord().bestTimeMillis())),
                    Placeholder.unparsed("rank", rank));
            return;
        }

        final OptionalLong previous = update.previousBestMillis();
        if (previous.isEmpty()) {
            this.messages.send(
                    player,
                    "record.first",
                    Placeholder.unparsed("time", best),
                    Placeholder.unparsed("rank", rank));
            return;
        }

        final String previousTime = formatTime(previous.orElseThrow());
        final String difference = formatTime(previous.orElseThrow() - elapsedMillis);
        if (completion.rank().isPresent() && completion.rank().getAsInt() == 1) {
            this.messages.send(
                    player,
                    "record.course-record",
                    Placeholder.unparsed("time", best),
                    Placeholder.unparsed("previous", previousTime),
                    Placeholder.unparsed("difference", difference));
            return;
        }
        this.messages.send(
                player,
                "record.improved",
                Placeholder.unparsed("time", best),
                Placeholder.unparsed("previous", previousTime),
                Placeholder.unparsed("difference", difference),
                Placeholder.unparsed("rank", rank));
    }

    private void fail(final Player player, final ActiveRun run) {
        final Course course = run.course();
        final FailBehavior behavior = course.settings().failBehavior();
        if (!course.settings().fallRecoveryEnabled() || behavior == FailBehavior.NONE) {
            return;
        }
        if (behavior == FailBehavior.END_ATTEMPT) {
            this.runs.leave(player.getUniqueId());
            this.placeholders.ended(player.getUniqueId());
            this.integrity.clear(player.getUniqueId());
            this.hud.clear(player);
            Bukkit.getPluginManager().callEvent(new ParkourFailEvent(
                    player,
                    CourseView.from(course),
                    false,
                    false));
            this.cues.play(
                    player,
                    RunCueService.Cue.FAIL,
                    Placeholder.unparsed("course", course.name()));
            this.messages.send(
                    player,
                    "run.fail-ended",
                    Placeholder.unparsed("course", course.name()));
            return;
        }

        final TriggerPoint target;
        final boolean timerReset;
        if (course.settings().resetTimerOnFail()) {
            final ActiveRun restarted = this.runs.restart(player.getUniqueId()).orElseThrow();
            this.placeholders.started(restarted);
            target = restarted.course().start().orElseThrow();
            timerReset = true;
        } else if (behavior == FailBehavior.COURSE_START) {
            final ActiveRun reset = this.runs.resetProgress(player.getUniqueId()).orElseThrow();
            target = reset.course().start().orElseThrow();
            timerReset = false;
        } else {
            target = run.recoveryPoint();
            timerReset = false;
        }

        if (!this.teleports.teleport(player, course, target.returnPosition())) {
            this.runs.leave(player.getUniqueId());
            this.placeholders.ended(player.getUniqueId());
            this.integrity.clear(player.getUniqueId());
            this.hud.clear(player);
            this.messages.send(player, "run.teleport-failed");
            return;
        }
        final ActiveRun current = this.runs.find(player.getUniqueId()).orElseThrow();
        this.placeholders.progressed(current);
        this.hud.showNow(player, current);
        Bukkit.getPluginManager().callEvent(new ParkourFailEvent(
                player,
                CourseView.from(course),
                true,
                timerReset));
        this.cues.play(
                player,
                RunCueService.Cue.FAIL,
                Placeholder.unparsed("course", course.name()));
        this.messages.send(
                player,
                "run.fail-recovered",
                Placeholder.unparsed("timer", timerReset ? "reset" : "continued"));
    }

    private void endForIntegrity(
            final Player player,
            final ActiveRun run,
            final IntegrityReason reason) {
        if (this.runs.leave(player.getUniqueId()).isEmpty()) {
            return;
        }
        this.placeholders.ended(player.getUniqueId());
        this.integrity.clear(player.getUniqueId());
        this.hud.clear(player);
        Bukkit.getPluginManager().callEvent(new ParkourIntegrityEvent(
                player,
                CourseView.from(run.course()),
                reason.key()));
        this.integrity.notifyStaff(player, run.course(), reason);
        this.messages.send(
                player,
                "run.integrity-ended",
                Placeholder.unparsed("reason", reason.key()));
    }

    private String formatTime(final long milliseconds) {
        return this.timeFormatter.format(
                milliseconds,
                this.configManager.snapshot().pluginConfig().timeFormat());
    }

    private static String formatRank(final OptionalInt rank) {
        return rank.isPresent() ? Integer.toString(rank.getAsInt()) : "-";
    }
}

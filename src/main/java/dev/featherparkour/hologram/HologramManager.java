package dev.featherparkour.hologram;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.LeaderboardSettings;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseChangeListener;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.course.LeaderboardLocation;
import dev.featherparkour.course.Position;
import dev.featherparkour.presentation.LeaderboardFormatter;
import dev.featherparkour.record.LeaderboardChangeListener;
import dev.featherparkour.record.LeaderboardEntry;
import dev.featherparkour.record.LeaderboardService;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.event.EventHandler;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.event.world.WorldLoadEvent;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

/** Detects optional providers and keeps leaderboard holograms synchronized. */
public final class HologramManager
        implements CourseChangeListener, LeaderboardChangeListener, Listener, AutoCloseable {
    private final JavaPlugin plugin;
    private final CourseManager courses;
    private final LeaderboardService leaderboards;
    private final ConfigManager configManager;
    private final LeaderboardFormatter formatter;
    private final MiniMessage miniMessage;
    private final Logger logger;
    private final Set<UUID> rendered = new HashSet<>();

    private HologramProvider provider = new NoHologramsProvider();
    private boolean initialized;
    private String lastFailure = "none";

    public HologramManager(
            final JavaPlugin plugin,
            final CourseManager courses,
            final LeaderboardService leaderboards,
            final ConfigManager configManager,
            final LeaderboardFormatter formatter,
            final MiniMessage miniMessage) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
        this.courses = Objects.requireNonNull(courses, "courses");
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.configManager = Objects.requireNonNull(configManager, "configManager");
        this.formatter = Objects.requireNonNull(formatter, "formatter");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
        this.logger = plugin.getLogger();
    }

    /** Detects integrations and preloads every configured leaderboard. */
    public CompletableFuture<Void> initialize() {
        if (this.initialized) {
            throw new IllegalStateException("HologramManager has already been initialized");
        }
        this.initialized = true;
        this.provider = selectProvider(false);
        this.courses.addChangeListener(this);
        this.leaderboards.addChangeListener(this);
        this.plugin.getServer().getPluginManager().registerEvents(this, this.plugin);
        return this.leaderboards.initialize(this.courses.courses());
    }

    /** Returns the currently active provider name. */
    public String providerName() {
        return this.provider.name();
    }

    /** Returns detailed provider and render diagnostics. */
    public HologramStatus status() {
        final int configured = (int) this.courses.courses().stream()
                .filter(course -> course.leaderboard().isPresent())
                .count();
        return new HologramStatus(
                this.provider.name(),
                this.provider.details(),
                configured,
                this.rendered.size(),
                this.lastFailure);
    }

    /** Re-renders all configured holograms after configuration or provider changes. */
    public void refreshAll() {
        for (final Course course : this.courses.courses()) {
            refreshCourse(course);
        }
    }

    /** Re-renders one course by name. */
    public boolean refresh(final String courseName) {
        final Optional<Course> course = this.courses.findByName(courseName);
        if (course.isEmpty()) {
            return false;
        }
        refreshCourse(course.orElseThrow());
        return true;
    }

    /** Re-detects integrations and rebuilds every configured leaderboard. */
    public void rebuildProvider() {
        try {
            this.provider.close();
        } catch (RuntimeException failure) {
            this.logger.log(Level.FINE, "Old hologram provider did not close cleanly", failure);
        }
        this.rendered.clear();
        this.lastFailure = "none";
        this.provider = selectProvider(false);
        refreshAll();
    }

    /** Re-renders holograms whose stored world has just become available. */
    @EventHandler
    public void onWorldLoad(final WorldLoadEvent event) {
        final World world = event.getWorld();
        for (final Course course : this.courses.courses()) {
            final Optional<LeaderboardLocation> location = course.leaderboard();
            if (location.isPresent()
                    && (location.orElseThrow().world().uuid().equals(world.getUID())
                    || location.orElseThrow().world().name().equals(world.getName()))) {
                refreshCourse(course);
            }
        }
    }


    @Override
    public void courseChanged(final UUID courseId) {
        final Optional<Course> course = this.courses.findById(courseId);
        if (course.isEmpty()) {
            this.leaderboards.removeCourse(courseId);
            safeRemove(courseId);
            return;
        }
        refreshCourse(course.orElseThrow());
    }

    @Override
    public void leaderboardChanged(
            final UUID courseId,
            final List<LeaderboardEntry> entries) {
        final Optional<Course> found = this.courses.findById(courseId);
        if (found.isEmpty()) {
            safeRemove(courseId);
            return;
        }
        try {
            renderCourse(found.orElseThrow(), entries);
        } catch (RuntimeException failure) {
            handleProviderFailure(failure);
        }
    }

    @Override
    public void close() {
        HandlerList.unregisterAll(this);
        try {
            this.provider.close();
        } catch (RuntimeException failure) {
            this.logger.log(Level.WARNING, "Could not cleanly remove parkour holograms", failure);
        } finally {
            this.rendered.clear();
            this.provider = new NoHologramsProvider();
        }
    }

    private void refreshCourse(final Course course) {
        if (course.leaderboard().isEmpty()) {
            safeRemove(course.id());
            return;
        }
        this.leaderboards.refresh(course.id()).exceptionally(failure -> {
            this.lastFailure = rootMessage(failure);
            this.logger.log(
                    Level.WARNING,
                    "Could not refresh leaderboard for " + course.name(),
                    failure);
            return List.of();
        });
    }

    private void renderCourse(
            final Course course,
            final List<LeaderboardEntry> entries) {
        final Optional<LeaderboardLocation> storedLocation = course.leaderboard();
        final LeaderboardSettings settings = this.configManager
                .snapshot()
                .pluginConfig()
                .leaderboard();
        if (storedLocation.isEmpty() || !settings.hologramsEnabled()) {
            safeRemove(course.id());
            return;
        }

        final World world = resolveWorld(storedLocation.orElseThrow());
        if (world == null) {
            safeRemove(course.id());
            return;
        }
        final Position position = storedLocation.orElseThrow().position();
        final Location location = new Location(
                world,
                position.x(),
                position.y(),
                position.z(),
                position.yaw(),
                position.pitch());
        this.provider.createOrUpdate(
                course.id(),
                new HologramRender(
                        location,
                        this.formatter.format(course, entries),
                        settings.textShadow(),
                        settings.seeThrough()));
        this.rendered.add(course.id());
        this.lastFailure = "none";
    }

    private HologramProvider selectProvider(final boolean skipFancy) {
        if (!skipFancy) {
            final Plugin fancy = enabledPlugin("FancyHolograms");
            if (fancy != null) {
                try {
                    return new FancyHologramsProvider(fancy, this.miniMessage);
                } catch (RuntimeException failure) {
                    this.lastFailure = rootMessage(failure);
                    this.logger.log(
                            Level.WARNING,
                            "FancyHolograms was detected but its API could not be initialized.",
                            failure);
                }
            }
        }

        final Plugin decent = enabledPlugin("DecentHolograms");
        if (decent != null) {
            try {
                return new DecentHologramsProvider(decent);
            } catch (RuntimeException failure) {
                this.lastFailure = rootMessage(failure);
                this.logger.log(
                        Level.WARNING,
                        "DecentHolograms was detected but its API could not be initialized.",
                        failure);
            }
        }
        return new NoHologramsProvider();
    }

    private Plugin enabledPlugin(final String name) {
        final Plugin dependency = this.plugin.getServer().getPluginManager().getPlugin(name);
        return dependency != null && dependency.isEnabled() ? dependency : null;
    }

    private World resolveWorld(final LeaderboardLocation location) {
        final World byId = Bukkit.getWorld(location.world().uuid());
        if (byId != null) {
            return byId;
        }
        return Bukkit.getWorld(location.world().name());
    }

    private void safeRemove(final UUID courseId) {
        try {
            this.provider.remove(courseId);
            this.rendered.remove(courseId);
        } catch (RuntimeException failure) {
            this.lastFailure = rootMessage(failure);
            this.logger.log(Level.WARNING, "Could not remove leaderboard hologram", failure);
        }
    }

    private void handleProviderFailure(final RuntimeException failure) {
        final String failedProvider = this.provider.name();
        this.lastFailure = rootMessage(failure);
        this.logger.log(
                Level.WARNING,
                failedProvider + " failed while updating a leaderboard hologram.",
                failure);
        try {
            this.provider.close();
        } catch (RuntimeException closeFailure) {
            failure.addSuppressed(closeFailure);
        }

        this.rendered.clear();
        this.provider = "FancyHolograms".equals(failedProvider)
                ? selectProvider(true)
                : new NoHologramsProvider();
        if ("None".equals(this.provider.name())) {
            return;
        }
        for (final Course course : this.courses.courses()) {
            try {
                renderCourse(course, this.leaderboards.cachedTop(course.id()));
            } catch (RuntimeException fallbackFailure) {
                this.lastFailure = rootMessage(fallbackFailure);
                this.logger.log(
                        Level.WARNING,
                        "Fallback hologram provider failed; holograms are disabled.",
                        fallbackFailure);
                try {
                    this.provider.close();
                } catch (RuntimeException closeFailure) {
                    fallbackFailure.addSuppressed(closeFailure);
                }
                this.rendered.clear();
                this.provider = new NoHologramsProvider();
                return;
            }
        }
    }

    private static String rootMessage(final Throwable failure) {
        Throwable current = failure;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        final String message = current.getMessage();
        return message == null || message.isBlank()
                ? current.getClass().getSimpleName()
                : message;
    }
}

package dev.featherparkour;

import dev.featherparkour.api.FeatherParkourApi;
import dev.featherparkour.api.internal.FeatherParkourApiImpl;
import dev.featherparkour.bootstrap.PaperMainThreadExecutor;
import dev.featherparkour.bootstrap.PluginState;
import dev.featherparkour.bootstrap.PluginStateController;
import dev.featherparkour.bootstrap.ServiceContainer;
import dev.featherparkour.command.AdminBlockSelector;
import dev.featherparkour.command.CourseCommandHandler;
import dev.featherparkour.command.HologramCommandHandler;
import dev.featherparkour.command.LeaderboardCommandHandler;
import dev.featherparkour.command.ParkourCommand;
import dev.featherparkour.command.QolCommandHandler;
import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.config.ConfigValidationException;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.database.DatabaseManager;
import dev.featherparkour.database.DatabaseMetadata;
import dev.featherparkour.database.repository.CourseRepository;
import dev.featherparkour.database.repository.LeaderboardRepository;
import dev.featherparkour.database.repository.RecordRepository;
import dev.featherparkour.database.repository.SqliteCourseRepository;
import dev.featherparkour.database.repository.SqliteLeaderboardRepository;
import dev.featherparkour.database.repository.SqliteRecordRepository;
import dev.featherparkour.hologram.HologramManager;
import dev.featherparkour.integrity.IntegrityManager;
import dev.featherparkour.integrity.TeleportTracker;
import dev.featherparkour.listener.ActiveRunListener;
import dev.featherparkour.listener.DynamicRunListener;
import dev.featherparkour.listener.TriggerListener;
import dev.featherparkour.placeholder.PlaceholderIntegration;
import dev.featherparkour.placeholder.PlaceholderService;
import dev.featherparkour.presentation.LeaderboardFormatter;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.presentation.TimeFormatter;
import dev.featherparkour.record.LeaderboardService;
import dev.featherparkour.run.CheckpointEffectService;
import dev.featherparkour.run.HudManager;
import dev.featherparkour.run.NanoClock;
import dev.featherparkour.run.ParkourController;
import dev.featherparkour.run.PlayerRunManager;
import dev.featherparkour.run.RunCueService;
import dev.featherparkour.run.TeleportService;
import dev.featherparkour.run.TimerManager;
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CompletionException;
import java.util.logging.Level;
import net.kyori.adventure.text.minimessage.MiniMessage;
import net.kyori.adventure.text.minimessage.tag.resolver.Placeholder;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

/** FeatherParkour's composition root and Paper entry point. */
public final class FeatherParkourPlugin extends JavaPlugin {
    private final PluginStateController state = new PluginStateController();
    private ServiceContainer services;

    @Override
    public void onEnable() {
        this.state.transition(PluginState.NEW, PluginState.STARTING);

        try {
            final MiniMessage miniMessage = MiniMessage.miniMessage();
            final ConfigManager configManager = new ConfigManager(this, miniMessage);
            configManager.initialize();

            final MessageService messages = new MessageService(configManager, miniMessage);
            final TimeFormatter timeFormatter = new TimeFormatter();
            final Path databaseFile = getDataFolder().toPath().resolve("featherparkour.db");
            final DatabaseManager databaseManager = new DatabaseManager(databaseFile);
            final CourseRepository courseRepository =
                    new SqliteCourseRepository(databaseManager);
            final RecordRepository recordRepository =
                    new SqliteRecordRepository(databaseManager);
            final LeaderboardRepository leaderboardRepository =
                    new SqliteLeaderboardRepository(databaseManager);
            final PaperMainThreadExecutor mainThread = new PaperMainThreadExecutor(this);
            final CourseManager courseManager = new CourseManager(
                    courseRepository,
                    mainThread);
            final LeaderboardService leaderboardService = new LeaderboardService(
                    recordRepository,
                    leaderboardRepository,
                    configManager,
                    mainThread);
            final PlaceholderService placeholderService = new PlaceholderService(
                    leaderboardService,
                    configManager,
                    timeFormatter,
                    getLogger());
            final HologramManager hologramManager = new HologramManager(
                    this,
                    courseManager,
                    leaderboardService,
                    configManager,
                    new LeaderboardFormatter(configManager, miniMessage, timeFormatter),
                    miniMessage);
            final PlaceholderIntegration placeholderIntegration =
                    new PlaceholderIntegration(this, placeholderService);
            final DynamicRunListener dynamicRunListener = new DynamicRunListener(this);
            final PlayerRunManager playerRunManager = new PlayerRunManager(
                    mainThread,
                    new TimerManager(NanoClock.system()),
                    dynamicRunListener);
            final HudManager hudManager = new HudManager(
                    this,
                    playerRunManager,
                    leaderboardService,
                    configManager,
                    timeFormatter,
                    miniMessage);
            dynamicRunListener.addActivityListener(hudManager);
            final TeleportTracker teleportTracker = new TeleportTracker();
            final IntegrityManager integrityManager = new IntegrityManager(
                    configManager,
                    messages);
            final ParkourController parkourController = new ParkourController(
                    this::isFeatherParkourReady,
                    courseManager,
                    playerRunManager,
                    leaderboardService,
                    placeholderService,
                    configManager,
                    messages,
                    timeFormatter,
                    new TeleportService(teleportTracker),
                    new CheckpointEffectService(configManager, getLogger()),
                    hudManager,
                    new RunCueService(configManager, miniMessage, getLogger()),
                    integrityManager,
                    getLogger());
            dynamicRunListener.attach(new ActiveRunListener(
                    parkourController,
                    playerRunManager,
                    teleportTracker));
            courseManager.addChangeListener(parkourController);
            final FeatherParkourApi api = new FeatherParkourApiImpl(
                    courseManager,
                    playerRunManager);
            getServer().getServicesManager().register(
                    FeatherParkourApi.class,
                    api,
                    this,
                    ServicePriority.Normal);

            this.services = new ServiceContainer(
                    configManager,
                    messages,
                    databaseManager,
                    courseRepository,
                    recordRepository,
                    leaderboardRepository,
                    courseManager,
                    leaderboardService,
                    hologramManager,
                    placeholderService,
                    placeholderIntegration,
                    playerRunManager,
                    hudManager,
                    parkourController,
                    dynamicRunListener);

            getServer().getPluginManager().registerEvents(
                    new TriggerListener(courseManager, parkourController),
                    this);
            registerCommands(
                    messages,
                    configManager,
                    courseManager,
                    leaderboardService,
                    hologramManager,
                    parkourController,
                    timeFormatter);
            initializePersistence(
                    databaseManager,
                    courseManager,
                    hologramManager,
                    placeholderIntegration);
        } catch (ConfigValidationException | RuntimeException exception) {
            failStartup(exception);
        }
    }

    @Override
    public void onDisable() {
        final PluginState currentState = this.state.current();
        if (currentState == PluginState.STOPPED || currentState == PluginState.STOPPING) {
            return;
        }

        this.state.transition(currentState, PluginState.STOPPING);
        if (this.services != null) {
            getServer().getServicesManager().unregisterAll(this);
            getServer().getConsoleSender().sendMessage(
                    this.services.messages().render("plugin.disabled"));
            this.services.close();
        }
        this.state.transition(PluginState.STOPPING, PluginState.STOPPED);
    }

    /** Reloads config.yml and lang.yml without replacing the active snapshot on failure. */
    public boolean reloadFeatherParkour() {
        if (!isFeatherParkourReady() || this.services == null) {
            return false;
        }

        try {
            this.services.configManager().reload();
            this.services.hudManager().reload();
            this.services.hologramManager().refreshAll();
            return true;
        } catch (ConfigValidationException exception) {
            getLogger().log(Level.WARNING, "Configuration reload rejected.", exception);
            return false;
        }
    }

    /** Returns whether all configuration, database, and course caches are ready. */
    public boolean isFeatherParkourReady() {
        return this.state.isReady();
    }

    private void initializePersistence(
            final DatabaseManager databaseManager,
            final CourseManager courseManager,
            final HologramManager hologramManager,
            final PlaceholderIntegration placeholderIntegration) {
        databaseManager.initialize().whenComplete((metadata, databaseFailure) ->
                getServer().getScheduler().runTask(this, () -> {
                    if (this.state.current() != PluginState.STARTING) {
                        return;
                    }
                    if (databaseFailure != null) {
                        completeStartup(null, databaseFailure, false);
                        return;
                    }
                    courseManager.initialize().whenComplete((ignored, courseFailure) -> {
                        if (courseFailure != null) {
                            completeStartup(metadata, courseFailure, false);
                            return;
                        }
                        hologramManager.initialize().whenComplete((unused, hologramFailure) -> {
                            if (hologramFailure != null) {
                                completeStartup(metadata, hologramFailure, false);
                                return;
                            }
                            boolean placeholdersEnabled = false;
                            try {
                                placeholdersEnabled = placeholderIntegration.initialize();
                            } catch (RuntimeException failure) {
                                getLogger().log(
                                        Level.WARNING,
                                        "PlaceholderAPI integration could not be enabled.",
                                        failure);
                            }
                            completeStartup(metadata, null, placeholdersEnabled);
                        });
                    });
                }));
    }

    private void completeStartup(
            final DatabaseMetadata metadata,
            final Throwable failure,
            final boolean placeholdersEnabled) {
        if (this.state.current() != PluginState.STARTING) {
            return;
        }
        if (failure != null) {
            failStartup(unwrap(failure));
            return;
        }

        this.state.transition(PluginState.STARTING, PluginState.READY);
        final int courses = this.services.courseManager().courses().size();
        final int triggers = this.services.courseManager().triggerIndex().size();
        final String holograms = this.services.hologramManager().providerName();
        final String hologramAdapter = this.services.hologramManager().status().adapter();
        getLogger().info(() -> "SQLite ready at " + metadata.file()
                + " using schema version " + metadata.schemaVersion()
                + "; loaded " + courses + " course(s) and " + triggers + " trigger(s)"
                + "; holograms: " + holograms + " (" + hologramAdapter + ")"
                + "; PlaceholderAPI: " + (placeholdersEnabled ? "enabled" : "not installed"));
        getServer().getConsoleSender().sendMessage(this.services.messages().render(
                "plugin.enabled",
                Placeholder.unparsed("version", getPluginMeta().getVersion()),
                Placeholder.unparsed("courses", Integer.toString(courses)),
                Placeholder.unparsed("triggers", Integer.toString(triggers))));
    }

    private void failStartup(final Throwable failure) {
        this.state.fail();
        getLogger().log(Level.SEVERE, "FeatherParkour could not start safely.", failure);
        if (this.services != null) {
            this.services.close();
        }
        getServer().getPluginManager().disablePlugin(this);
    }

    private void registerCommands(
            final MessageService messages,
            final ConfigManager configManager,
            final CourseManager courseManager,
            final LeaderboardService leaderboardService,
            final HologramManager hologramManager,
            final ParkourController parkourController,
            final TimeFormatter timeFormatter) {
        final CourseCommandHandler courseHandler = new CourseCommandHandler(
                this,
                this::isFeatherParkourReady,
                configManager,
                courseManager,
                messages,
                new AdminBlockSelector());
        final LeaderboardCommandHandler leaderboardHandler = new LeaderboardCommandHandler(
                this::isFeatherParkourReady,
                courseManager,
                leaderboardService,
                configManager,
                messages,
                timeFormatter,
                getLogger());
        final QolCommandHandler qolHandler = new QolCommandHandler(
                this,
                courseManager,
                leaderboardService,
                configManager,
                messages,
                timeFormatter);
        final HologramCommandHandler hologramHandler = new HologramCommandHandler(
                hologramManager,
                messages);
        final ParkourCommand parkourCommand = new ParkourCommand(
                this,
                messages,
                courseManager,
                courseHandler,
                leaderboardHandler,
                parkourController,
                qolHandler,
                hologramHandler);
        getLifecycleManager().registerEventHandler(LifecycleEvents.COMMANDS, event ->
                event.registrar().register(
                        parkourCommand.create().build(),
                        "Lightweight parkour for modern Paper servers.",
                        List.of("pk")));
    }

    private static Throwable unwrap(final Throwable failure) {
        if (failure instanceof CompletionException && failure.getCause() != null) {
            return failure.getCause();
        }
        return failure;
    }
}

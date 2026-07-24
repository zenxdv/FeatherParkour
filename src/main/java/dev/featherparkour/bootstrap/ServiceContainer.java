package dev.featherparkour.bootstrap;

import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.database.DatabaseManager;
import dev.featherparkour.database.repository.CourseRepository;
import dev.featherparkour.database.repository.LeaderboardRepository;
import dev.featherparkour.database.repository.RecordRepository;
import dev.featherparkour.hologram.HologramManager;
import dev.featherparkour.listener.DynamicRunListener;
import dev.featherparkour.placeholder.PlaceholderIntegration;
import dev.featherparkour.placeholder.PlaceholderService;
import dev.featherparkour.presentation.MessageService;
import dev.featherparkour.record.LeaderboardService;
import dev.featherparkour.run.HudManager;
import dev.featherparkour.run.ParkourController;
import dev.featherparkour.run.PlayerRunManager;
import java.util.Objects;

/** Holds the services assembled by FeatherParkour's composition root. */
public record ServiceContainer(
        ConfigManager configManager,
        MessageService messages,
        DatabaseManager databaseManager,
        CourseRepository courseRepository,
        RecordRepository recordRepository,
        LeaderboardRepository leaderboardRepository,
        CourseManager courseManager,
        LeaderboardService leaderboardService,
        HologramManager hologramManager,
        PlaceholderService placeholderService,
        PlaceholderIntegration placeholderIntegration,
        PlayerRunManager playerRunManager,
        HudManager hudManager,
        ParkourController parkourController,
        DynamicRunListener dynamicRunListener) implements AutoCloseable {

    public ServiceContainer {
        Objects.requireNonNull(configManager, "configManager");
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(databaseManager, "databaseManager");
        Objects.requireNonNull(courseRepository, "courseRepository");
        Objects.requireNonNull(recordRepository, "recordRepository");
        Objects.requireNonNull(leaderboardRepository, "leaderboardRepository");
        Objects.requireNonNull(courseManager, "courseManager");
        Objects.requireNonNull(leaderboardService, "leaderboardService");
        Objects.requireNonNull(hologramManager, "hologramManager");
        Objects.requireNonNull(placeholderService, "placeholderService");
        Objects.requireNonNull(placeholderIntegration, "placeholderIntegration");
        Objects.requireNonNull(playerRunManager, "playerRunManager");
        Objects.requireNonNull(hudManager, "hudManager");
        Objects.requireNonNull(parkourController, "parkourController");
        Objects.requireNonNull(dynamicRunListener, "dynamicRunListener");
    }

    /** Ends transient attempts and optional integrations before closing persistence. */
    @Override
    public void close() {
        this.parkourController.close();
        this.dynamicRunListener.close();
        this.hudManager.close();
        this.placeholderIntegration.close();
        this.hologramManager.close();
        this.placeholderService.close();
        this.leaderboardService.close();
        this.databaseManager.close();
    }
}

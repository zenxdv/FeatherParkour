package dev.featherparkour.api;

import dev.featherparkour.api.model.CourseView;
import dev.featherparkour.api.model.ParkourRunView;
import java.util.Collection;
import java.util.Optional;
import java.util.UUID;

/** Public read-only FeatherParkour integration API. */
public interface FeatherParkourApi {
    /** Returns all currently loaded courses. */
    Collection<CourseView> courses();

    /** Finds a course case-insensitively by name. */
    Optional<CourseView> findCourse(String name);

    /** Returns an active run snapshot when the player is currently running. */
    Optional<ParkourRunView> activeRun(UUID playerId);

    /** Returns whether a player currently has an active attempt. */
    boolean isRunning(UUID playerId);
}

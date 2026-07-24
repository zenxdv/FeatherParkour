package dev.featherparkour.api.model;

import dev.featherparkour.course.Course;
import java.util.Objects;
import java.util.UUID;

/** Stable read-only course summary exposed to other plugins. */
public record CourseView(
        UUID id,
        String name,
        UUID worldId,
        String worldName,
        int checkpoints,
        double failHeight,
        boolean runnable,
        boolean leaderboardConfigured) {

    public CourseView {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(worldId, "worldId");
        Objects.requireNonNull(worldName, "worldName");
    }

    /** Creates an API view from the internal immutable course. */
    public static CourseView from(final Course course) {
        Objects.requireNonNull(course, "course");
        return new CourseView(
                course.id(),
                course.name(),
                course.world().uuid(),
                course.world().name(),
                course.checkpoints().size(),
                course.failHeight(),
                course.isRunnable(),
                course.leaderboard().isPresent());
    }
}

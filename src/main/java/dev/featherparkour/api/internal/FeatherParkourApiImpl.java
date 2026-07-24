package dev.featherparkour.api.internal;

import dev.featherparkour.api.FeatherParkourApi;
import dev.featherparkour.api.model.CourseView;
import dev.featherparkour.api.model.ParkourRunView;
import dev.featherparkour.course.CourseManager;
import dev.featherparkour.run.PlayerRunManager;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Main-thread-backed implementation registered through Paper's services manager. */
public final class FeatherParkourApiImpl implements FeatherParkourApi {
    private final CourseManager courses;
    private final PlayerRunManager runs;

    public FeatherParkourApiImpl(
            final CourseManager courses,
            final PlayerRunManager runs) {
        this.courses = Objects.requireNonNull(courses, "courses");
        this.runs = Objects.requireNonNull(runs, "runs");
    }

    @Override
    public Collection<CourseView> courses() {
        return this.courses.courses().stream().map(CourseView::from).toList();
    }

    @Override
    public Optional<CourseView> findCourse(final String name) {
        return this.courses.findByName(name).map(CourseView::from);
    }

    @Override
    public Optional<ParkourRunView> activeRun(final UUID playerId) {
        return this.runs.find(playerId)
                .map(run -> ParkourRunView.from(run, this.runs.elapsedMillis(run)));
    }

    @Override
    public boolean isRunning(final UUID playerId) {
        return this.runs.hasActiveRun(playerId);
    }
}

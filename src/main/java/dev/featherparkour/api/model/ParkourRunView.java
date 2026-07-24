package dev.featherparkour.api.model;

import dev.featherparkour.run.ActiveRun;
import java.util.Objects;
import java.util.UUID;

/** Stable read-only snapshot of an active run. */
public record ParkourRunView(
        UUID playerId,
        CourseView course,
        long elapsedMillis,
        int completedCheckpoints,
        int totalCheckpoints) {

    public ParkourRunView {
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(course, "course");
        if (elapsedMillis < 0L || completedCheckpoints < 0 || totalCheckpoints < 0) {
            throw new IllegalArgumentException("run values must not be negative");
        }
    }

    /** Creates an API view from the internal run snapshot. */
    public static ParkourRunView from(final ActiveRun run, final long elapsedMillis) {
        Objects.requireNonNull(run, "run");
        return new ParkourRunView(
                run.playerId(),
                CourseView.from(run.course()),
                elapsedMillis,
                run.completedCheckpoints(),
                run.course().checkpoints().size());
    }
}

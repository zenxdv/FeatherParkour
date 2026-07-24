package dev.featherparkour.run;

import java.util.Objects;
import java.util.Optional;

/** Immutable result returned when a player activates a finish trigger. */
public record FinishAttempt(
        FinishStatus status,
        Optional<ActiveRun> run,
        long elapsedMillis) {

    public FinishAttempt {
        Objects.requireNonNull(status, "status");
        run = Objects.requireNonNull(run, "run");
        if (elapsedMillis < 0L) {
            throw new IllegalArgumentException("elapsedMillis must not be negative");
        }
        if (status == FinishStatus.FINISHED && run.isEmpty()) {
            throw new IllegalArgumentException("A finished attempt requires its run snapshot");
        }
        if (status != FinishStatus.FINISHED && elapsedMillis != 0L) {
            throw new IllegalArgumentException("Only finished attempts may contain elapsed time");
        }
    }

    /** Creates an unsuccessful finish result. */
    public static FinishAttempt unsuccessful(final FinishStatus status) {
        if (status == FinishStatus.FINISHED) {
            throw new IllegalArgumentException("Use the finished factory for successful attempts");
        }
        return new FinishAttempt(status, Optional.empty(), 0L);
    }

    /** Creates a successful finish result. */
    public static FinishAttempt finished(final ActiveRun run, final long elapsedMillis) {
        return new FinishAttempt(FinishStatus.FINISHED, Optional.of(run), elapsedMillis);
    }
}

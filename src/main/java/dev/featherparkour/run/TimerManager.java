package dev.featherparkour.run;

import java.util.Objects;

/** Creates and measures monotonic parkour timers without scheduling per-player tasks. */
public final class TimerManager {
    private final NanoClock clock;

    public TimerManager(final NanoClock clock) {
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /** Returns a new timer start timestamp. */
    public long start() {
        return this.clock.nanoTime();
    }

    /** Returns elapsed nanoseconds from a prior start timestamp. */
    public long elapsedNanos(final long startedAtNanos) {
        return Math.max(0L, this.clock.nanoTime() - startedAtNanos);
    }

    /** Returns elapsed milliseconds from a prior start timestamp. */
    public long elapsedMillis(final long startedAtNanos) {
        return elapsedNanos(startedAtNanos) / 1_000_000L;
    }
}

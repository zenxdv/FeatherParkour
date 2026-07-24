package dev.featherparkour.database;

import java.util.Objects;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Creates clearly named non-daemon threads for FeatherParkour persistence work. */
final class NamedThreadFactory implements ThreadFactory {
    private final String prefix;
    private final AtomicInteger sequence = new AtomicInteger();

    NamedThreadFactory(final String prefix) {
        this.prefix = Objects.requireNonNull(prefix, "prefix");
    }

    @Override
    public Thread newThread(final Runnable task) {
        final Thread thread = new Thread(task, this.prefix + '-' + this.sequence.incrementAndGet());
        thread.setDaemon(false);
        thread.setUncaughtExceptionHandler((ignored, throwable) ->
                throwable.printStackTrace(System.err));
        return thread;
    }
}

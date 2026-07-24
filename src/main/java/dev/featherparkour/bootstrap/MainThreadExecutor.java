package dev.featherparkour.bootstrap;

/** Executes cache and Paper-facing work on the server's primary thread. */
public interface MainThreadExecutor {
    /** Returns whether the current thread is Paper's primary server thread. */
    boolean isMainThread();

    /** Executes the task now when already on the main thread, otherwise schedules it. */
    void execute(Runnable task);
}

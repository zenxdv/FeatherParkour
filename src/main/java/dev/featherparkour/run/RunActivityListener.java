package dev.featherparkour.run;

/** Receives active-run count changes so expensive listeners can be registered dynamically. */
@FunctionalInterface
public interface RunActivityListener {
    /** Called on Paper's primary thread after the active-run count changes. */
    void activeRunCountChanged(int activeRuns);
}

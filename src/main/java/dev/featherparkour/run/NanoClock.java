package dev.featherparkour.run;

/** Supplies monotonic nanosecond timestamps for parkour timing. */
@FunctionalInterface
public interface NanoClock {
    /** Returns the current monotonic nanosecond timestamp. */
    long nanoTime();

    /** Returns the system monotonic clock. */
    static NanoClock system() {
        return System::nanoTime;
    }
}

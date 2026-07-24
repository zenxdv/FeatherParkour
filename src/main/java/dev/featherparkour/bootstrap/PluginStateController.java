package dev.featherparkour.bootstrap;

import java.util.Objects;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Owns the plugin lifecycle state and rejects invalid state transitions.
 *
 * <p>This keeps lifecycle decisions explicit instead of scattering booleans throughout the
 * plugin.</p>
 */
public final class PluginStateController {
    private final AtomicReference<PluginState> state = new AtomicReference<>(PluginState.NEW);

    /** Returns the current state. */
    public PluginState current() {
        return this.state.get();
    }

    /** Returns whether the plugin is ready to serve player actions. */
    public boolean isReady() {
        return current() == PluginState.READY;
    }

    /**
     * Atomically transitions from the expected state to the next state.
     *
     * @throws IllegalStateException when another state is currently active
     */
    public void transition(final PluginState expected, final PluginState next) {
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(next, "next");

        if (!this.state.compareAndSet(expected, next)) {
            throw new IllegalStateException(
                    "Expected plugin state " + expected + " but was " + this.state.get());
        }
    }

    /** Moves the plugin to a failed state when startup cannot complete. */
    public void fail() {
        this.state.set(PluginState.FAILED);
    }
}

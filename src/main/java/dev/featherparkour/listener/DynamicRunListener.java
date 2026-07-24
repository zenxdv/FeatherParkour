package dev.featherparkour.listener;

import dev.featherparkour.run.RunActivityListener;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Bukkit;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.plugin.java.JavaPlugin;

/** Registers movement-related listeners only while at least one run is active. */
public final class DynamicRunListener implements RunActivityListener, AutoCloseable {
    private final JavaPlugin plugin;
    private final List<RunActivityListener> activityListeners = new CopyOnWriteArrayList<>();

    private Listener listener;
    private boolean registered;

    public DynamicRunListener(final JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    /** Attaches the listener instance before any run can start. */
    public void attach(final Listener newListener) {
        requireMainThread();
        if (this.listener != null) {
            throw new IllegalStateException("Dynamic run listener is already attached");
        }
        this.listener = Objects.requireNonNull(newListener, "newListener");
    }

    /** Adds an additional lightweight active-run lifecycle observer. */
    public void addActivityListener(final RunActivityListener listener) {
        this.activityListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    @Override
    public void activeRunCountChanged(final int activeRuns) {
        requireMainThread();
        if (activeRuns < 0) {
            throw new IllegalArgumentException("activeRuns must not be negative");
        }
        if (activeRuns > 0) {
            register();
        } else {
            unregister();
        }
        for (final RunActivityListener observer : this.activityListeners) {
            observer.activeRunCountChanged(activeRuns);
        }
    }

    /** Returns whether the active-only listener is currently registered. */
    public boolean isRegistered() {
        return this.registered;
    }

    @Override
    public void close() {
        requireMainThread();
        unregister();
        this.activityListeners.clear();
    }

    private void register() {
        if (this.registered) {
            return;
        }
        if (this.listener == null) {
            throw new IllegalStateException("Dynamic run listener has not been attached");
        }
        this.plugin.getServer().getPluginManager().registerEvents(this.listener, this.plugin);
        this.registered = true;
    }

    private void unregister() {
        if (!this.registered || this.listener == null) {
            return;
        }
        HandlerList.unregisterAll(this.listener);
        this.registered = false;
    }

    private static void requireMainThread() {
        if (!Bukkit.isPrimaryThread()) {
            throw new IllegalStateException("Listener registration must run on the main thread");
        }
    }
}

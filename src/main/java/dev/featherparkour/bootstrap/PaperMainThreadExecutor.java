package dev.featherparkour.bootstrap;

import java.util.Objects;
import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/** Paper-backed main-thread executor used by asynchronous service callbacks. */
public final class PaperMainThreadExecutor implements MainThreadExecutor {
    private final JavaPlugin plugin;

    public PaperMainThreadExecutor(final JavaPlugin plugin) {
        this.plugin = Objects.requireNonNull(plugin, "plugin");
    }

    @Override
    public boolean isMainThread() {
        return Bukkit.isPrimaryThread();
    }

    @Override
    public void execute(final Runnable task) {
        Objects.requireNonNull(task, "task");
        if (isMainThread()) {
            task.run();
            return;
        }
        this.plugin.getServer().getScheduler().runTask(this.plugin, task);
    }
}

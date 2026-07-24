package dev.featherparkour.hologram;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.plugin.Plugin;

/** Reflection-backed DecentHolograms DHAPI integration. */
public final class DecentHologramsProvider implements HologramProvider {
    private static final String API_CLASS = "eu.decentsoftware.holograms.api.DHAPI";

    private final Class<?> apiClass;
    private final LegacyComponentSerializer serializer =
            LegacyComponentSerializer.legacySection();
    private final Set<UUID> owned = new HashSet<>();

    public DecentHologramsProvider(final Plugin dependency) {
        Objects.requireNonNull(dependency, "dependency");
        this.apiClass = ReflectionSupport.load(
                dependency.getClass().getClassLoader(),
                API_CLASS);
    }

    @Override
    public String name() {
        return "DecentHolograms";
    }

    @Override
    public String details() {
        return "DecentHolograms DHAPI";
    }

    @Override
    public void createOrUpdate(final UUID courseId, final HologramRender render) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(render, "render");
        final String name = HologramNames.forCourse(courseId);
        final List<String> lines = render.lines().stream()
                .map(this.serializer::serialize)
                .toList();
        Object existing = ReflectionSupport.invokeStatic(this.apiClass, "getHologram", name);
        if (existing == null) {
            if (!ReflectionSupport.invokeStaticIfPresent(
                    this.apiClass,
                    "createHologram",
                    name,
                    render.location(),
                    false,
                    lines)) {
                ReflectionSupport.invokeStatic(
                        this.apiClass,
                        "createHologram",
                        name,
                        render.location(),
                        lines);
            }
            existing = ReflectionSupport.invokeStatic(this.apiClass, "getHologram", name);
            if (existing == null) {
                throw new IllegalStateException(
                        "DecentHolograms did not register the new hologram " + name);
            }
        } else {
            move(existing, render);
            ReflectionSupport.invokeStatic(this.apiClass, "setHologramLines", existing, lines);
        }
        this.owned.add(courseId);
    }

    @Override
    public void remove(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        final String name = HologramNames.forCourse(courseId);
        final Object existing = ReflectionSupport.invokeStatic(
                this.apiClass,
                "getHologram",
                name);
        if (existing != null
                && !ReflectionSupport.invokeStaticIfPresent(
                        this.apiClass,
                        "removeHologram",
                        name)
                && !ReflectionSupport.invokeStaticIfPresent(
                        this.apiClass,
                        "removeHologram",
                        existing)
                && !ReflectionSupport.invokeIfPresent(existing, "delete")
                && !ReflectionSupport.invokeIfPresent(existing, "destroy")) {
            throw new IllegalStateException(
                    "DecentHolograms exposes no supported removal method");
        }
        this.owned.remove(courseId);
    }

    private void move(final Object existing, final HologramRender render) {
        if (ReflectionSupport.invokeStaticIfPresent(
                this.apiClass,
                "moveHologram",
                existing,
                render.location())
                || ReflectionSupport.invokeStaticIfPresent(
                        this.apiClass,
                        "setHologramLocation",
                        existing,
                        render.location())
                || ReflectionSupport.invokeIfPresent(
                        existing,
                        "setLocation",
                        render.location())
                || ReflectionSupport.invokeIfPresent(
                        existing,
                        "teleport",
                        render.location())) {
            return;
        }
        throw new IllegalStateException(
                "DecentHolograms exposes no supported location update method");
    }

    @Override
    public void close() {
        for (final UUID courseId : List.copyOf(this.owned)) {
            remove(courseId);
        }
    }
}

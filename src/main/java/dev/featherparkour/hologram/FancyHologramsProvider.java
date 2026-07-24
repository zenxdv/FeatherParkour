package dev.featherparkour.hologram;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Location;
import org.bukkit.plugin.Plugin;

/** Reflection adapter for the stable FancyHolograms v2 API and current API family. */
public final class FancyHologramsProvider implements HologramProvider {
    private static final List<String> API_PLUGIN_CLASSES = List.of(
            "de.oliver.fancyholograms.api.FancyHologramsPlugin",
            "com.fancyinnovations.fancyholograms.api.FancyHologramsPlugin");
    private static final List<String> TEXT_DATA_CLASSES = List.of(
            "de.oliver.fancyholograms.api.data.TextHologramData",
            "com.fancyinnovations.fancyholograms.api.data.TextHologramData");

    private final MiniMessage miniMessage;
    private final Object manager;
    private final Class<?> textDataClass;
    private final String adapter;
    private final Set<UUID> owned = new HashSet<>();

    public FancyHologramsProvider(final Plugin dependency, final MiniMessage miniMessage) {
        Objects.requireNonNull(dependency, "dependency");
        this.miniMessage = Objects.requireNonNull(miniMessage, "miniMessage");
        final ClassLoader loader = dependency.getClass().getClassLoader();
        this.textDataClass = loadFirst(loader, TEXT_DATA_CLASSES);
        this.manager = resolveManager(dependency, loader);
        this.adapter = this.textDataClass.getName().startsWith("de.oliver")
                ? "FancyHolograms stable API"
                : "FancyHolograms current API";
    }

    @Override
    public String name() {
        return "FancyHolograms";
    }

    @Override
    public String details() {
        return this.adapter;
    }

    @Override
    public void createOrUpdate(final UUID courseId, final HologramRender render) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(render, "render");
        final String name = HologramNames.forCourse(courseId);
        final List<String> lines = render.lines().stream()
                .map(this.miniMessage::serialize)
                .toList();
        final Object existing = find(name).orElse(null);
        if (existing == null) {
            final Object data = createData(name, render.location());
            configureData(data, render, lines);
            final Object hologram = ReflectionSupport.invoke(this.manager, "create", data);
            ReflectionSupport.invokeIfPresent(hologram, "setPersistent", false);
            addToManager(hologram);
            update(hologram);
            if (find(name).isEmpty()) {
                throw new IllegalStateException(
                        "FancyHolograms did not register the new hologram " + name);
            }
        } else {
            final Object data = ReflectionSupport.invoke(existing, "getData");
            setLocation(data, render.location());
            configureData(data, render, lines);
            update(existing);
        }
        this.owned.add(courseId);
    }

    @Override
    public void remove(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        final String name = HologramNames.forCourse(courseId);
        final Object existing = find(name).orElse(null);
        if (existing != null
                && !ReflectionSupport.invokeIfPresent(this.manager, "removeHologram", existing)
                && !ReflectionSupport.invokeIfPresent(this.manager, "remove", existing)
                && !ReflectionSupport.invokeIfPresent(this.manager, "removeHologram", name)) {
            ReflectionSupport.invokeIfPresent(this.manager, "remove", name);
        }
        this.owned.remove(courseId);
    }

    @Override
    public void close() {
        for (final UUID courseId : List.copyOf(this.owned)) {
            remove(courseId);
        }
    }

    private Optional<Object> find(final String name) {
        final Object result;
        if (ReflectionSupport.hasMethod(this.manager, "getHologram", name)) {
            result = ReflectionSupport.invoke(this.manager, "getHologram", name);
        } else if (ReflectionSupport.hasMethod(this.manager, "findHologram", name)) {
            result = ReflectionSupport.invoke(this.manager, "findHologram", name);
        } else {
            throw new IllegalStateException(
                    "FancyHolograms manager has no hologram lookup method");
        }
        return ReflectionSupport.asOptional(result);
    }

    private Object createData(final String name, final Location location) {
        if (ReflectionSupport.hasCompatibleConstructor(this.textDataClass, name, location)) {
            return ReflectionSupport.construct(this.textDataClass, name, location);
        }
        if (ReflectionSupport.hasStaticMethod(this.textDataClass, "getDefault", name)) {
            final Object data = ReflectionSupport.invokeStatic(
                    this.textDataClass,
                    "getDefault",
                    name);
            setLocation(data, location);
            return data;
        }
        throw new IllegalStateException(
                "No supported TextHologramData factory found on "
                        + this.textDataClass.getName());
    }

    private void addToManager(final Object hologram) {
        if (ReflectionSupport.invokeIfPresent(this.manager, "addHologram", hologram)
                || ReflectionSupport.invokeIfPresent(this.manager, "add", hologram)
                || ReflectionSupport.invokeIfPresent(this.manager, "register", hologram)) {
            return;
        }
        throw new IllegalStateException("FancyHolograms manager has no registration method");
    }

    private static void update(final Object hologram) {
        final boolean forced = ReflectionSupport.invokeIfPresent(hologram, "forceUpdate");
        final boolean queued = ReflectionSupport.invokeIfPresent(hologram, "queueUpdate");
        if (!forced && !queued) {
            ReflectionSupport.invokeIfPresent(hologram, "updateHologram");
            ReflectionSupport.invokeIfPresent(hologram, "update");
        }
    }

    private static void configureData(
            final Object data,
            final HologramRender render,
            final List<String> lines) {
        if (!ReflectionSupport.invokeIfPresent(data, "setText", lines)
                && !ReflectionSupport.invokeIfPresent(data, "setLines", lines)) {
            throw new IllegalStateException("FancyHolograms text data has no text setter");
        }
        ReflectionSupport.invokeIfPresent(data, "setPersistent", false);
        ReflectionSupport.invokeIfPresent(data, "setTextShadow", render.textShadow());
        ReflectionSupport.invokeIfPresent(data, "setSeeThrough", render.seeThrough());
    }

    private static void setLocation(final Object data, final Location location) {
        if (!ReflectionSupport.invokeIfPresent(data, "setLocation", location)) {
            ReflectionSupport.invokeIfPresent(data, "location", location);
        }
    }

    private static Object resolveManager(
            final Plugin dependency,
            final ClassLoader loader) {
        for (final String className : API_PLUGIN_CLASSES) {
            try {
                final Class<?> apiClass = Class.forName(className, true, loader);
                if (ReflectionSupport.hasStaticMethod(apiClass, "get")) {
                    final Object api = ReflectionSupport.invokeStatic(apiClass, "get");
                    if (api != null && ReflectionSupport.hasMethod(api, "getHologramManager")) {
                        return ReflectionSupport.invoke(api, "getHologramManager");
                    }
                }
            } catch (ClassNotFoundException ignored) {
                // Try the next supported API family.
            }
        }
        if (ReflectionSupport.hasMethod(dependency, "getHologramManager")) {
            return ReflectionSupport.invoke(dependency, "getHologramManager");
        }
        if (ReflectionSupport.hasMethod(dependency, "getHologramsManager")) {
            return ReflectionSupport.invoke(dependency, "getHologramsManager");
        }
        throw new IllegalStateException(
                "FancyHolograms does not expose a supported hologram manager");
    }

    private static Class<?> loadFirst(
            final ClassLoader loader,
            final List<String> classNames) {
        for (final String className : classNames) {
            try {
                return Class.forName(className, true, loader);
            } catch (ClassNotFoundException ignored) {
                // Try the next supported API family.
            }
        }
        throw new IllegalStateException(
                "FancyHolograms was found, but no supported TextHologramData class exists");
    }
}

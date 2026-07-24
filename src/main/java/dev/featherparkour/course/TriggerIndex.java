package dev.featherparkour.course;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Immutable constant-time index of every registered FeatherParkour trigger block. */
public final class TriggerIndex {
    private static final TriggerIndex EMPTY = new TriggerIndex(Map.of());

    private final Map<BlockKey, TriggerReference> triggers;

    private TriggerIndex(final Map<BlockKey, TriggerReference> triggers) {
        this.triggers = Map.copyOf(triggers);
    }

    /** Returns an empty trigger index. */
    public static TriggerIndex empty() {
        return EMPTY;
    }

    /** Builds and globally validates an index from complete course definitions. */
    public static TriggerIndex build(final Collection<Course> courses) {
        Objects.requireNonNull(courses, "courses");
        final Map<BlockKey, TriggerReference> triggers = new LinkedHashMap<>();
        for (final Course course : courses) {
            addCourse(triggers, Objects.requireNonNull(course, "course"));
        }
        return triggers.isEmpty() ? EMPTY : new TriggerIndex(triggers);
    }

    /** Finds the course action assigned to the exact block, if one exists. */
    public Optional<TriggerReference> find(final BlockKey block) {
        return Optional.ofNullable(this.triggers.get(Objects.requireNonNull(block, "block")));
    }

    /** Returns the number of exact trigger blocks in the index. */
    public int size() {
        return this.triggers.size();
    }

    private static void addCourse(
            final Map<BlockKey, TriggerReference> triggers,
            final Course course) {
        course.start().ifPresent(start -> add(
                triggers,
                BlockKey.of(course.world(), start.trigger()),
                TriggerReference.start(course.id())));
        course.finish().ifPresent(finish -> add(
                triggers,
                BlockKey.of(course.world(), finish),
                TriggerReference.finish(course.id())));
        for (final Checkpoint checkpoint : course.checkpoints()) {
            add(
                    triggers,
                    BlockKey.of(course.world(), checkpoint.point().trigger()),
                    TriggerReference.checkpoint(course.id(), checkpoint.order()));
        }
    }

    private static void add(
            final Map<BlockKey, TriggerReference> triggers,
            final BlockKey key,
            final TriggerReference reference) {
        final TriggerReference existing = triggers.putIfAbsent(key, reference);
        if (existing != null) {
            throw new TriggerConflictException(key, existing, reference);
        }
    }
}

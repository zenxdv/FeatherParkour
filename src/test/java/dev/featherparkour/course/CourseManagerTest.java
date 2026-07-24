package dev.featherparkour.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.featherparkour.bootstrap.MainThreadExecutor;
import dev.featherparkour.database.repository.CourseRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;

final class CourseManagerTest {
    private static final Instant NOW = Instant.parse("2026-07-24T12:00:00Z");
    private static final CourseSettings SETTINGS = new CourseSettings(
            true,
            false,
            FailBehavior.LATEST_CHECKPOINT,
            TeleportBehavior.RESET_VELOCITY,
            true,
            true,
            true);

    @Test
    void initializesCreatesUpdatesAndDeletesCache() {
        final InMemoryCourseRepository repository = new InMemoryCourseRepository();
        final CourseManager manager = new CourseManager(repository, new ImmediateMainThread());
        manager.initialize().join();

        final WorldReference world = new WorldReference(UUID.randomUUID(), "world");
        final Course created = manager.create("House", world, 40.0D, SETTINGS, NOW).join();
        assertEquals(List.of("House"), manager.courseNames());

        final TriggerPoint start = new TriggerPoint(
                new BlockPosition(1, 64, 1),
                new Position(1.5D, 64.1D, 1.5D, 0.0F, 0.0F));
        final Course updated = manager.update(
                "house",
                course -> course.withStart(start, NOW.plusSeconds(1L))).join();
        assertEquals(created.id(), updated.id());
        assertEquals(1, manager.triggerIndex().size());

        assertTrue(manager.delete("HOUSE").join());
        assertTrue(manager.courses().isEmpty());
        assertEquals(0, manager.triggerIndex().size());
    }

    @Test
    void rejectsDuplicateNamesCaseInsensitively() {
        final InMemoryCourseRepository repository = new InMemoryCourseRepository();
        final CourseManager manager = new CourseManager(repository, new ImmediateMainThread());
        manager.initialize().join();
        final WorldReference world = new WorldReference(UUID.randomUUID(), "world");
        manager.create("House", world, 40.0D, SETTINGS, NOW).join();

        final Exception failure = assertThrows(
                Exception.class,
                () -> manager.create("house", world, 40.0D, SETTINGS, NOW).join());
        assertTrue(rootCause(failure) instanceof CourseOperationException);
        assertEquals(
                CourseOperationReason.ALREADY_EXISTS,
                ((CourseOperationException) rootCause(failure)).reason());
    }


    @Test
    void notifiesListenersAfterUpdateAndDelete() {
        final InMemoryCourseRepository repository = new InMemoryCourseRepository();
        final CourseManager manager = new CourseManager(repository, new ImmediateMainThread());
        manager.initialize().join();
        final List<UUID> changed = new ArrayList<>();
        manager.addChangeListener(changed::add);
        final WorldReference world = new WorldReference(UUID.randomUUID(), "world");
        final Course course = manager.create("House", world, 40.0D, SETTINGS, NOW).join();

        manager.update("House", current -> current.withFailHeight(30.0D, NOW)).join();
        manager.delete("House").join();

        assertEquals(List.of(course.id(), course.id()), changed);
    }

    @Test
    void findByNameReturnsEmptyForInvalidInput() {
        final CourseManager manager = new CourseManager(
                new InMemoryCourseRepository(),
                new ImmediateMainThread());
        manager.initialize().join();

        assertFalse(manager.findByName("   ").isPresent());
    }

    private static Throwable rootCause(final Throwable failure) {
        Throwable current = failure;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static final class ImmediateMainThread implements MainThreadExecutor {
        @Override
        public boolean isMainThread() {
            return true;
        }

        @Override
        public void execute(final Runnable task) {
            task.run();
        }
    }

    private static final class InMemoryCourseRepository implements CourseRepository {
        private final List<Course> courses = new ArrayList<>();

        @Override
        public CompletableFuture<List<Course>> findAll() {
            return CompletableFuture.completedFuture(List.copyOf(this.courses));
        }

        @Override
        public CompletableFuture<Optional<Course>> findById(final UUID courseId) {
            return CompletableFuture.completedFuture(this.courses.stream()
                    .filter(course -> course.id().equals(courseId))
                    .findFirst());
        }

        @Override
        public CompletableFuture<Optional<Course>> findByNormalizedName(
                final String normalizedName) {
            return CompletableFuture.completedFuture(this.courses.stream()
                    .filter(course -> course.normalizedName().equals(normalizedName))
                    .findFirst());
        }

        @Override
        public CompletableFuture<Void> save(final Course course) {
            this.courses.removeIf(existing -> existing.id().equals(course.id()));
            this.courses.add(course);
            return CompletableFuture.completedFuture(null);
        }

        @Override
        public CompletableFuture<Boolean> delete(final UUID courseId) {
            return CompletableFuture.completedFuture(
                    this.courses.removeIf(course -> course.id().equals(courseId)));
        }
    }
}

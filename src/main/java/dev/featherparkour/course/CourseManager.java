package dev.featherparkour.course;

import dev.featherparkour.bootstrap.MainThreadExecutor;
import dev.featherparkour.database.repository.CourseRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.UnaryOperator;

/**
 * Owns the immutable runtime course cache and serializes administration mutations.
 *
 * <p>Persistence always succeeds before the Paper-thread snapshot is replaced.</p>
 */
public final class CourseManager {
    private final CourseRepository repository;
    private final MainThreadExecutor mainThread;

    private volatile CourseSnapshot snapshot = CourseSnapshot.empty();
    private boolean initialized;
    private boolean mutationInProgress;
    private final List<CourseChangeListener> changeListeners = new ArrayList<>();

    public CourseManager(
            final CourseRepository repository,
            final MainThreadExecutor mainThread) {
        this.repository = Objects.requireNonNull(repository, "repository");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
    }

    /** Loads all persisted courses and builds the initial trigger index. */
    public CompletableFuture<Void> initialize() {
        requireMainThread();
        if (this.initialized) {
            return CompletableFuture.completedFuture(null);
        }

        final CompletableFuture<Void> result = new CompletableFuture<>();
        this.repository.findAll().whenComplete((courses, failure) ->
                this.mainThread.execute(() -> {
                    if (failure != null) {
                        result.completeExceptionally(unwrap(failure));
                        return;
                    }
                    try {
                        this.snapshot = CourseSnapshot.of(courses);
                        this.initialized = true;
                        result.complete(null);
                    } catch (RuntimeException exception) {
                        result.completeExceptionally(exception);
                    }
                }));
        return result;
    }

    /** Returns all cached courses sorted by display name. */
    public List<Course> courses() {
        return this.snapshot.courses();
    }

    /** Returns cached course names for command suggestions. */
    public List<String> courseNames() {
        return this.snapshot.courses().stream().map(Course::name).toList();
    }

    /** Finds a cached course by case-insensitive name. */
    public Optional<Course> findByName(final String name) {
        Objects.requireNonNull(name, "name");
        final String normalized;
        try {
            normalized = Course.normalizeName(name);
        } catch (IllegalArgumentException exception) {
            return Optional.empty();
        }
        return Optional.ofNullable(this.snapshot.byName().get(normalized));
    }

    /** Finds a cached course by UUID. */
    public Optional<Course> findById(final UUID id) {
        return Optional.ofNullable(this.snapshot.byId().get(Objects.requireNonNull(id, "id")));
    }

    /** Returns the current immutable trigger index. */
    public TriggerIndex triggerIndex() {
        return this.snapshot.triggerIndex();
    }

    /** Registers a listener for successful updates and deletions. */
    public void addChangeListener(final CourseChangeListener listener) {
        requireMainThread();
        this.changeListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /** Creates and persists a new incomplete course. */
    public CompletableFuture<Course> create(
            final String name,
            final WorldReference world,
            final double failHeight,
            final CourseSettings settings,
            final Instant now) {
        requireReadyMainThread();
        final String normalized = Course.normalizeName(name);
        if (this.snapshot.byName().containsKey(normalized)) {
            return failed(CourseOperationReason.ALREADY_EXISTS, "Course already exists");
        }
        if (!beginMutation()) {
            return failed(CourseOperationReason.BUSY, "Another course change is still saving");
        }

        final Course course;
        try {
            course = Course.create(name, world, failHeight, settings, now);
            validateSnapshot(withAdded(this.snapshot.courses(), course));
        } catch (RuntimeException exception) {
            endMutation();
            return failed(reasonFor(exception), exception.getMessage(), exception);
        }

        return persist(
                this.repository.save(course),
                () -> this.snapshot = CourseSnapshot.of(withAdded(this.snapshot.courses(), course)),
                course);
    }

    /** Persists a transformed copy of one existing course. */
    public CompletableFuture<Course> update(
            final String courseName,
            final UnaryOperator<Course> transformer) {
        requireReadyMainThread();
        Objects.requireNonNull(transformer, "transformer");
        final Optional<Course> found = findByName(courseName);
        if (found.isEmpty()) {
            return failed(CourseOperationReason.NOT_FOUND, "Course was not found");
        }
        if (!beginMutation()) {
            return failed(CourseOperationReason.BUSY, "Another course change is still saving");
        }

        final Course current = found.orElseThrow();
        final Course candidate;
        try {
            candidate = Objects.requireNonNull(transformer.apply(current), "candidate");
            if (!candidate.id().equals(current.id())) {
                throw new IllegalArgumentException("Course updates must preserve the course id");
            }
            if (!candidate.normalizedName().equals(current.normalizedName())) {
                throw new IllegalArgumentException("Course updates must preserve the course name");
            }
            validateSnapshot(withReplaced(this.snapshot.courses(), candidate));
        } catch (TriggerConflictException exception) {
            endMutation();
            return failed(
                    CourseOperationReason.TRIGGER_CONFLICT,
                    exception.getMessage(),
                    exception);
        } catch (RuntimeException exception) {
            endMutation();
            return failed(reasonFor(exception), exception.getMessage(), exception);
        }

        return persist(
                this.repository.save(candidate),
                () -> {
                    this.snapshot = CourseSnapshot.of(
                            withReplaced(this.snapshot.courses(), candidate));
                    notifyCourseChanged(candidate.id());
                },
                candidate);
    }

    /** Deletes one course and all database rows that cascade from it. */
    public CompletableFuture<Boolean> delete(final String courseName) {
        requireReadyMainThread();
        final Optional<Course> found = findByName(courseName);
        if (found.isEmpty()) {
            return failed(CourseOperationReason.NOT_FOUND, "Course was not found");
        }
        if (!beginMutation()) {
            return failed(CourseOperationReason.BUSY, "Another course change is still saving");
        }

        final Course course = found.orElseThrow();
        final CompletableFuture<Boolean> result = new CompletableFuture<>();
        this.repository.delete(course.id()).whenComplete((deleted, failure) ->
                this.mainThread.execute(() -> {
                    try {
                        if (failure != null) {
                            result.completeExceptionally(unwrap(failure));
                            return;
                        }
                        if (!Boolean.TRUE.equals(deleted)) {
                            result.completeExceptionally(new CourseOperationException(
                                    CourseOperationReason.NOT_FOUND,
                                    "Course disappeared before it could be deleted"));
                            return;
                        }
                        this.snapshot = CourseSnapshot.of(
                                withRemoved(this.snapshot.courses(), course.id()));
                        notifyCourseChanged(course.id());
                        result.complete(true);
                    } finally {
                        endMutation();
                    }
                }));
        return result;
    }

    private <T> CompletableFuture<T> persist(
            final CompletableFuture<Void> databaseOperation,
            final Runnable cacheMutation,
            final T value) {
        final CompletableFuture<T> result = new CompletableFuture<>();
        databaseOperation.whenComplete((ignored, failure) ->
                this.mainThread.execute(() -> {
                    try {
                        if (failure != null) {
                            result.completeExceptionally(unwrap(failure));
                            return;
                        }
                        cacheMutation.run();
                        result.complete(value);
                    } catch (RuntimeException exception) {
                        result.completeExceptionally(exception);
                    } finally {
                        endMutation();
                    }
                }));
        return result;
    }

    private void notifyCourseChanged(final UUID courseId) {
        for (final CourseChangeListener listener : List.copyOf(this.changeListeners)) {
            listener.courseChanged(courseId);
        }
    }

    private boolean beginMutation() {
        requireMainThread();
        if (this.mutationInProgress) {
            return false;
        }
        this.mutationInProgress = true;
        return true;
    }

    private void endMutation() {
        requireMainThread();
        this.mutationInProgress = false;
    }

    private void requireReadyMainThread() {
        requireMainThread();
        if (!this.initialized) {
            throw new CourseOperationException(
                    CourseOperationReason.NOT_INITIALIZED,
                    "Course manager has not finished initializing");
        }
    }

    private void requireMainThread() {
        if (!this.mainThread.isMainThread()) {
            throw new IllegalStateException("CourseManager must be called from the main thread");
        }
    }

    private static void validateSnapshot(final Collection<Course> courses) {
        TriggerIndex.build(courses);
    }

    private static List<Course> withAdded(
            final List<Course> courses,
            final Course added) {
        final List<Course> updated = new ArrayList<>(courses);
        updated.add(added);
        return updated;
    }

    private static List<Course> withReplaced(
            final List<Course> courses,
            final Course replacement) {
        return courses.stream()
                .map(course -> course.id().equals(replacement.id()) ? replacement : course)
                .toList();
    }

    private static List<Course> withRemoved(
            final List<Course> courses,
            final UUID removedId) {
        return courses.stream().filter(course -> !course.id().equals(removedId)).toList();
    }

    private static <T> CompletableFuture<T> failed(
            final CourseOperationReason reason,
            final String message) {
        return CompletableFuture.failedFuture(new CourseOperationException(reason, message));
    }

    private static <T> CompletableFuture<T> failed(
            final CourseOperationReason reason,
            final String message,
            final Throwable cause) {
        return CompletableFuture.failedFuture(
                new CourseOperationException(reason, message, cause));
    }


    private static CourseOperationReason reasonFor(final RuntimeException exception) {
        if (exception instanceof TriggerConflictException) {
            return CourseOperationReason.TRIGGER_CONFLICT;
        }
        final String message = exception.getMessage();
        if (message != null && message.toLowerCase(java.util.Locale.ROOT).contains("trigger")) {
            return CourseOperationReason.TRIGGER_CONFLICT;
        }
        return CourseOperationReason.INVALID_COURSE;
    }

    private static Throwable unwrap(final Throwable failure) {
        if (failure instanceof java.util.concurrent.CompletionException
                && failure.getCause() != null) {
            return failure.getCause();
        }
        return failure;
    }

    private record CourseSnapshot(
            List<Course> courses,
            Map<UUID, Course> byId,
            Map<String, Course> byName,
            TriggerIndex triggerIndex) {

        private static CourseSnapshot empty() {
            return new CourseSnapshot(List.of(), Map.of(), Map.of(), TriggerIndex.empty());
        }

        private static CourseSnapshot of(final Collection<Course> courses) {
            Objects.requireNonNull(courses, "courses");
            final List<Course> sorted = courses.stream()
                    .sorted(Comparator.comparing(Course::name, String.CASE_INSENSITIVE_ORDER))
                    .toList();
            final Map<UUID, Course> byId = new LinkedHashMap<>();
            final Map<String, Course> byName = new LinkedHashMap<>();
            for (final Course course : sorted) {
                if (byId.putIfAbsent(course.id(), course) != null) {
                    throw new IllegalArgumentException("Duplicate course id in cache");
                }
                if (byName.putIfAbsent(course.normalizedName(), course) != null) {
                    throw new IllegalArgumentException("Duplicate course name in cache");
                }
            }
            return new CourseSnapshot(
                    List.copyOf(sorted),
                    Map.copyOf(byId),
                    Map.copyOf(byName),
                    TriggerIndex.build(sorted));
        }
    }
}

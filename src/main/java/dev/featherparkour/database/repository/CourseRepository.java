package dev.featherparkour.database.repository;

import dev.featherparkour.course.Course;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous persistence boundary for complete course definitions. */
public interface CourseRepository {
    CompletableFuture<List<Course>> findAll();

    CompletableFuture<Optional<Course>> findById(UUID courseId);

    CompletableFuture<Optional<Course>> findByNormalizedName(String normalizedName);

    CompletableFuture<Void> save(Course course);

    CompletableFuture<Boolean> delete(UUID courseId);
}

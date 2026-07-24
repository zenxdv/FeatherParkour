package dev.featherparkour.database.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.featherparkour.course.Course;
import dev.featherparkour.database.DatabaseManager;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class SqliteCourseRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void roundTripsCompleteCourseAndDeletesChildren() {
        final UUID courseId = UUID.randomUUID();
        final Course expected = RepositoryTestData.completeCourse(courseId);

        try (DatabaseManager database = new DatabaseManager(
                this.temporaryDirectory.resolve("courses.db"))) {
            database.initialize().join();
            final CourseRepository repository = new SqliteCourseRepository(database);

            repository.save(expected).join();

            assertEquals(expected, repository.findById(courseId).join().orElseThrow());
            assertEquals(
                    expected,
                    repository.findByNormalizedName("parkour house").join().orElseThrow());
            assertEquals(List.of(expected), repository.findAll().join());
            assertTrue(repository.delete(courseId).join());
            assertFalse(repository.findById(courseId).join().isPresent());
            assertFalse(repository.delete(courseId).join());
        }
    }
}

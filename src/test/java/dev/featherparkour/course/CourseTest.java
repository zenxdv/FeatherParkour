package dev.featherparkour.course;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class CourseTest {
    private static final CourseSettings SETTINGS = new CourseSettings(
            true,
            false,
            FailBehavior.LATEST_CHECKPOINT,
            TeleportBehavior.RESET_VELOCITY,
            true,
            true,
            true);

    @Test
    void newCourseIsIncompleteUntilStartAndFinishExist() {
        final Course course = Course.create(
                "Parkour House",
                new WorldReference(UUID.randomUUID(), "world"),
                40.0D,
                SETTINGS,
                Instant.parse("2026-07-24T12:00:00Z"));

        assertFalse(course.isRunnable());
    }

    @Test
    void completeCourseIsRunnable() {
        final UUID courseId = UUID.randomUUID();
        final Instant now = Instant.parse("2026-07-24T12:00:00Z");
        final Course course = new Course(
                courseId,
                "Parkour House",
                "parkour house",
                new WorldReference(UUID.randomUUID(), "world"),
                Optional.of(new TriggerPoint(
                        new BlockPosition(1, 64, 1),
                        new Position(1.5D, 65.0D, 1.5D, 0.0F, 0.0F))),
                Optional.of(new BlockPosition(10, 70, 10)),
                List.of(new Checkpoint(
                        UUID.randomUUID(),
                        courseId,
                        1,
                        new TriggerPoint(
                                new BlockPosition(5, 67, 5),
                                new Position(5.5D, 68.0D, 5.5D, 90.0F, 0.0F)))),
                Optional.empty(),
                40.0D,
                SETTINGS,
                now,
                now);

        assertTrue(course.isRunnable());
    }

    @Test
    void immutableEditorsMaintainCheckpointOrder() {
        final Instant now = Instant.parse("2026-07-24T12:00:00Z");
        final Course original = Course.create(
                "Editors",
                new WorldReference(UUID.randomUUID(), "world"),
                40.0D,
                SETTINGS,
                now);
        final TriggerPoint point = new TriggerPoint(
                new BlockPosition(3, 64, 3),
                new Position(3.5D, 64.1D, 3.5D, 0.0F, 0.0F));

        final Course added = original.addCheckpoint(point, now.plusSeconds(1L));
        final Course removed = added.removeLastCheckpoint(now.plusSeconds(2L));

        assertEquals(1, added.checkpoints().getFirst().order());
        assertTrue(removed.checkpoints().isEmpty());
        assertTrue(removed.updatedAt().isAfter(original.updatedAt()));
    }

    @Test
    void duplicateTriggerLocationsAreRejected() {
        final UUID courseId = UUID.randomUUID();
        final BlockPosition duplicate = new BlockPosition(1, 64, 1);
        final Instant now = Instant.parse("2026-07-24T12:00:00Z");

        assertThrows(IllegalArgumentException.class, () -> new Course(
                courseId,
                "Duplicate",
                "duplicate",
                new WorldReference(UUID.randomUUID(), "world"),
                Optional.of(new TriggerPoint(
                        duplicate,
                        new Position(1.5D, 65.0D, 1.5D, 0.0F, 0.0F))),
                Optional.of(duplicate),
                List.of(),
                Optional.empty(),
                40.0D,
                SETTINGS,
                now,
                now));
    }
}

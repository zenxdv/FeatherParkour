package dev.featherparkour.course;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class TriggerIndexTest {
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
    void indexesStartFinishAndCheckpoints() {
        final Course course = completeCourse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                new BlockPosition(1, 64, 1));

        final TriggerIndex index = TriggerIndex.build(List.of(course));

        assertEquals(3, index.size());
        assertEquals(
                TriggerType.START,
                index.find(BlockKey.of(course.world(), new BlockPosition(1, 64, 1)))
                        .orElseThrow()
                        .type());
    }

    @Test
    void rejectsTriggersSharedAcrossCoursesInOneWorld() {
        final UUID world = UUID.randomUUID();
        final BlockPosition duplicate = new BlockPosition(1, 64, 1);
        final Course first = completeCourse(UUID.randomUUID(), world, duplicate);
        final Course second = completeCourse(UUID.randomUUID(), world, duplicate);

        assertThrows(
                TriggerConflictException.class,
                () -> TriggerIndex.build(List.of(first, second)));
    }

    @Test
    void permitsSameCoordinatesInDifferentWorlds() {
        final BlockPosition sharedCoordinates = new BlockPosition(1, 64, 1);
        final Course first = completeCourse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                sharedCoordinates);
        final Course second = completeCourse(
                UUID.randomUUID(),
                UUID.randomUUID(),
                sharedCoordinates);

        assertEquals(6, TriggerIndex.build(List.of(first, second)).size());
    }

    private static Course completeCourse(
            final UUID courseId,
            final UUID worldId,
            final BlockPosition start) {
        return new Course(
                courseId,
                "Course-" + courseId,
                Course.normalizeName("Course-" + courseId),
                new WorldReference(worldId, "world"),
                Optional.of(new TriggerPoint(
                        start,
                        new Position(
                                start.x() + 0.5D,
                                start.y() + 0.1D,
                                start.z() + 0.5D,
                                0.0F,
                                0.0F))),
                Optional.of(new BlockPosition(start.x() + 10, start.y(), start.z())),
                List.of(new Checkpoint(
                        UUID.randomUUID(),
                        courseId,
                        1,
                        new TriggerPoint(
                                new BlockPosition(start.x() + 5, start.y(), start.z()),
                                new Position(
                                        start.x() + 5.5D,
                                        start.y() + 0.1D,
                                        start.z() + 0.5D,
                                        0.0F,
                                        0.0F)))),
                Optional.empty(),
                40.0D,
                SETTINGS,
                NOW,
                NOW);
    }
}

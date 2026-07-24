package dev.featherparkour.database.repository;

import dev.featherparkour.course.BlockPosition;
import dev.featherparkour.course.Checkpoint;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseSettings;
import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.LeaderboardLocation;
import dev.featherparkour.course.Position;
import dev.featherparkour.course.TeleportBehavior;
import dev.featherparkour.course.TriggerPoint;
import dev.featherparkour.course.WorldReference;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class RepositoryTestData {
    private RepositoryTestData() {
    }

    static Course completeCourse(final UUID courseId) {
        final Instant created = Instant.parse("2026-07-24T12:00:00Z");
        return new Course(
                courseId,
                "Parkour House",
                "parkour house",
                new WorldReference(
                        UUID.fromString("11111111-1111-1111-1111-111111111111"),
                        "world"),
                Optional.of(new TriggerPoint(
                        new BlockPosition(1, 64, 1),
                        new Position(1.5D, 65.0D, 1.5D, 45.0F, 0.0F))),
                Optional.of(new BlockPosition(10, 70, 10)),
                List.of(
                        new Checkpoint(
                                UUID.fromString("22222222-2222-2222-2222-222222222222"),
                                courseId,
                                1,
                                new TriggerPoint(
                                        new BlockPosition(4, 66, 4),
                                        new Position(4.5D, 67.0D, 4.5D, 90.0F, 0.0F))),
                        new Checkpoint(
                                UUID.fromString("33333333-3333-3333-3333-333333333333"),
                                courseId,
                                2,
                                new TriggerPoint(
                                        new BlockPosition(7, 68, 7),
                                        new Position(7.5D, 69.0D, 7.5D, 180.0F, 0.0F)))),
                Optional.of(new LeaderboardLocation(
                        new WorldReference(
                                UUID.fromString("44444444-4444-4444-4444-444444444444"),
                                "lobby"),
                        new Position(20.5D, 80.0D, 20.5D, 0.0F, 0.0F))),
                35.5D,
                new CourseSettings(
                        true,
                        false,
                        FailBehavior.LATEST_CHECKPOINT,
                        TeleportBehavior.RESET_VELOCITY,
                        true,
                        true,
                        true),
                created,
                created.plusSeconds(30L));
    }
}

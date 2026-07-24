package dev.featherparkour.run;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.featherparkour.bootstrap.MainThreadExecutor;
import dev.featherparkour.course.BlockPosition;
import dev.featherparkour.course.Checkpoint;
import dev.featherparkour.course.Course;
import dev.featherparkour.course.CourseSettings;
import dev.featherparkour.course.FailBehavior;
import dev.featherparkour.course.Position;
import dev.featherparkour.course.TeleportBehavior;
import dev.featherparkour.course.TriggerPoint;
import dev.featherparkour.course.WorldReference;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

final class PlayerRunManagerTest {
    @Test
    void requiresOrderedCheckpointsBeforeFinishing() {
        final MutableClock clock = new MutableClock();
        final List<Integer> counts = new ArrayList<>();
        final PlayerRunManager manager = new PlayerRunManager(
                new ImmediateMainThread(),
                new TimerManager(clock),
                counts::add);
        final Course course = courseWithTwoCheckpoints();
        final UUID playerId = UUID.randomUUID();

        manager.start(playerId, course);
        assertEquals(List.of(1), counts);
        assertEquals(
                CheckpointProgress.OUT_OF_ORDER,
                manager.checkpoint(playerId, course.id(), 2));
        assertEquals(
                FinishStatus.CHECKPOINTS_MISSING,
                manager.finish(playerId, course.id()).status());

        assertEquals(
                CheckpointProgress.REACHED,
                manager.checkpoint(playerId, course.id(), 1));
        assertEquals(
                CheckpointProgress.ALREADY_REACHED,
                manager.checkpoint(playerId, course.id(), 1));
        assertEquals(
                CheckpointProgress.REACHED,
                manager.checkpoint(playerId, course.id(), 2));

        clock.advanceMillis(18_472L);
        final FinishAttempt finished = manager.finish(playerId, course.id());
        assertEquals(FinishStatus.FINISHED, finished.status());
        assertEquals(18_472L, finished.elapsedMillis());
        assertFalse(manager.hasActiveRun(playerId));
        assertEquals(List.of(1, 0), counts);
    }

    @Test
    void restartResetsTimerAndCheckpointProgress() {
        final MutableClock clock = new MutableClock();
        final PlayerRunManager manager = new PlayerRunManager(
                new ImmediateMainThread(),
                new TimerManager(clock),
                ignored -> { });
        final Course course = courseWithTwoCheckpoints();
        final UUID playerId = UUID.randomUUID();

        manager.start(playerId, course);
        manager.checkpoint(playerId, course.id(), 1);
        clock.advanceMillis(5_000L);
        final ActiveRun restarted = manager.restart(playerId).orElseThrow();
        assertEquals(0, restarted.completedCheckpoints());
        assertEquals(course.start().orElseThrow(), restarted.recoveryPoint());

        clock.advanceMillis(250L);
        assertEquals(250L, manager.elapsedMillis(restarted));
    }

    @Test
    void replacingRunDoesNotDuplicateActiveCount() {
        final MutableClock clock = new MutableClock();
        final List<Integer> counts = new ArrayList<>();
        final PlayerRunManager manager = new PlayerRunManager(
                new ImmediateMainThread(),
                new TimerManager(clock),
                counts::add);
        final UUID playerId = UUID.randomUUID();

        manager.start(playerId, courseWithTwoCheckpoints());
        manager.start(playerId, courseWithTwoCheckpoints());

        assertEquals(1, manager.size());
        assertEquals(List.of(1), counts);
        assertTrue(manager.leave(playerId).isPresent());
        assertEquals(List.of(1, 0), counts);
    }

    private static Course courseWithTwoCheckpoints() {
        final UUID courseId = UUID.randomUUID();
        final TriggerPoint start = point(0, 64, 0);
        final Instant now = Instant.parse("2026-07-24T12:00:00Z");
        return new Course(
                courseId,
                "Test Course",
                "test course",
                new WorldReference(UUID.randomUUID(), "world"),
                Optional.of(start),
                Optional.of(new BlockPosition(10, 70, 10)),
                List.of(
                        new Checkpoint(UUID.randomUUID(), courseId, 1, point(3, 66, 3)),
                        new Checkpoint(UUID.randomUUID(), courseId, 2, point(6, 68, 6))),
                Optional.empty(),
                30.0D,
                new CourseSettings(
                        true,
                        false,
                        FailBehavior.LATEST_CHECKPOINT,
                        TeleportBehavior.RESET_VELOCITY,
                        true,
                        true,
                        true),
                now,
                now);
    }

    private static TriggerPoint point(final int x, final int y, final int z) {
        return new TriggerPoint(
                new BlockPosition(x, y, z),
                new Position(x + 0.5D, y + 0.1D, z + 0.5D, 0.0F, 0.0F));
    }

    private static final class MutableClock implements NanoClock {
        private long now;

        @Override
        public long nanoTime() {
            return this.now;
        }

        private void advanceMillis(final long milliseconds) {
            this.now += milliseconds * 1_000_000L;
        }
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
}

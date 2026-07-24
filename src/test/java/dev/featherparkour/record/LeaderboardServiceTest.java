package dev.featherparkour.record;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.featherparkour.bootstrap.MainThreadExecutor;
import dev.featherparkour.database.repository.LeaderboardRepository;
import dev.featherparkour.database.repository.RecordRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

final class LeaderboardServiceTest {
    private static final UUID COURSE_ID = UUID.fromString(
            "11111111-1111-1111-1111-111111111111");
    private static final UUID PLAYER_ID = UUID.fromString(
            "22222222-2222-2222-2222-222222222222");

    @Test
    void refreshesTopCacheAndNotifiesListeners() {
        final PlayerRecord record = record(18_472L);
        final List<LeaderboardEntry> top = List.of(new LeaderboardEntry(1, record));
        final AtomicInteger notifications = new AtomicInteger();
        final LeaderboardService service = new LeaderboardService(
                new FixedRecordRepository(null, Optional.empty()),
                new FixedLeaderboardRepository(top, OptionalInt.of(1)),
                () -> 10,
                new DirectMainThreadExecutor());
        service.addChangeListener((courseId, entries) -> notifications.incrementAndGet());

        assertEquals(top, service.refresh(COURSE_ID).join());
        assertEquals(top, service.cachedTop(COURSE_ID));
        assertEquals(1, notifications.get());
    }

    @Test
    void recordsFinishAndWarmsSynchronousPlayerStatistics() {
        final PlayerRecord stored = record(18_472L);
        final RecordUpdateResult update = new RecordUpdateResult(
                true,
                OptionalLong.empty(),
                stored);
        final RecordRepository records = new FixedRecordRepository(update, Optional.of(stored));
        final List<LeaderboardEntry> top = List.of(new LeaderboardEntry(1, stored));
        final LeaderboardService service = new LeaderboardService(
                records,
                new FixedLeaderboardRepository(top, OptionalInt.of(1)),
                () -> 10,
                new DirectMainThreadExecutor());

        final RecordCompletion completion = service.recordFinish(
                COURSE_ID,
                PLAYER_ID,
                "Ralph",
                18_472L).join();

        assertTrue(completion.update().improved());
        assertEquals(18_472L, service.cachedBest(COURSE_ID, PLAYER_ID)
                .orElseThrow()
                .bestTimeMillis());
        assertEquals(1, service.cachedRank(COURSE_ID, PLAYER_ID).orElseThrow());
        assertEquals(top, service.cachedTop(COURSE_ID));
    }

    @Test
    void invalidatesOtherCachedRanksWhenARecordImproves() {
        final UUID otherPlayer = UUID.fromString(
                "33333333-3333-3333-3333-333333333333");
        final PlayerRecord stored = record(18_472L);
        final RecordUpdateResult update = new RecordUpdateResult(
                true,
                OptionalLong.of(20_000L),
                stored);
        final FixedRecordRepository records = new FixedRecordRepository(
                update,
                Optional.of(new PlayerRecord(
                        COURSE_ID,
                        otherPlayer,
                        "Other",
                        19_000L,
                        Instant.parse("2026-07-24T11:00:00Z"))));
        final LeaderboardService service = new LeaderboardService(
                records,
                new FixedLeaderboardRepository(
                        List.of(new LeaderboardEntry(1, stored)),
                        OptionalInt.of(2)),
                () -> 10,
                new DirectMainThreadExecutor());
        service.warmPlayer(COURSE_ID, otherPlayer).join();
        assertEquals(2, service.cachedRank(COURSE_ID, otherPlayer).orElseThrow());

        service.recordFinish(COURSE_ID, PLAYER_ID, "Ralph", 18_472L).join();

        assertTrue(service.cachedRank(COURSE_ID, otherPlayer).isEmpty());
        assertEquals(2, service.cachedRank(COURSE_ID, PLAYER_ID).orElseThrow());
    }

    @Test
    void rejectsWorkAfterClose() {
        final LeaderboardService service = new LeaderboardService(
                new FixedRecordRepository(null, Optional.empty()),
                new FixedLeaderboardRepository(List.of(), OptionalInt.empty()),
                () -> 10,
                new DirectMainThreadExecutor());
        service.close();

        assertThrows(IllegalStateException.class, () -> service.refresh(COURSE_ID));
    }

    private static PlayerRecord record(final long time) {
        return new PlayerRecord(
                COURSE_ID,
                PLAYER_ID,
                "Ralph",
                time,
                Instant.parse("2026-07-24T12:00:00Z"));
    }

    private static final class DirectMainThreadExecutor implements MainThreadExecutor {
        @Override
        public boolean isMainThread() {
            return true;
        }

        @Override
        public void execute(final Runnable task) {
            task.run();
        }
    }

    private static final class FixedRecordRepository implements RecordRepository {
        private final RecordUpdateResult update;
        private final Optional<PlayerRecord> found;

        private FixedRecordRepository(
                final RecordUpdateResult update,
                final Optional<PlayerRecord> found) {
            this.update = update;
            this.found = found;
        }

        @Override
        public CompletableFuture<Optional<PlayerRecord>> find(
                final UUID courseId,
                final UUID playerId) {
            return CompletableFuture.completedFuture(this.found);
        }

        @Override
        public CompletableFuture<RecordUpdateResult> saveIfBetter(
                final PlayerRecord candidate) {
            return CompletableFuture.completedFuture(this.update);
        }
    }

    private static final class FixedLeaderboardRepository implements LeaderboardRepository {
        private final List<LeaderboardEntry> top;
        private final OptionalInt rank;

        private FixedLeaderboardRepository(
                final List<LeaderboardEntry> top,
                final OptionalInt rank) {
            this.top = top;
            this.rank = rank;
        }

        @Override
        public CompletableFuture<List<LeaderboardEntry>> findTop(
                final UUID courseId,
                final int limit) {
            return CompletableFuture.completedFuture(this.top);
        }

        @Override
        public CompletableFuture<OptionalInt> findRank(
                final UUID courseId,
                final UUID playerId) {
            return CompletableFuture.completedFuture(this.rank);
        }
    }
}

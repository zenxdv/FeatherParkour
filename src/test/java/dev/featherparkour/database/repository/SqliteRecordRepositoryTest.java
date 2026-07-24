package dev.featherparkour.database.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.featherparkour.course.Course;
import dev.featherparkour.database.DatabaseManager;
import dev.featherparkour.record.LeaderboardEntry;
import dev.featherparkour.record.PlayerRecord;
import dev.featherparkour.record.RecordUpdateResult;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.OptionalInt;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class SqliteRecordRepositoryTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void storesOnlyFasterTimesAndReturnsDeterministicRanks() {
        final UUID courseId = UUID.randomUUID();
        final Course course = RepositoryTestData.completeCourse(courseId);
        final UUID steveId = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
        final UUID alexId = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
        final UUID bobId = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
        final Instant baseTime = Instant.parse("2026-07-24T12:00:00Z");

        try (DatabaseManager database = new DatabaseManager(
                this.temporaryDirectory.resolve("records.db"))) {
            database.initialize().join();
            new SqliteCourseRepository(database).save(course).join();
            final RecordRepository records = new SqliteRecordRepository(database);
            final LeaderboardRepository leaderboard =
                    new SqliteLeaderboardRepository(database);

            final PlayerRecord firstSteve = new PlayerRecord(
                    courseId, steveId, "Steve", 20_000L, baseTime);
            final RecordUpdateResult inserted = records.saveIfBetter(firstSteve).join();
            assertTrue(inserted.improved());
            assertTrue(inserted.previousBestMillis().isEmpty());

            final RecordUpdateResult slower = records.saveIfBetter(new PlayerRecord(
                    courseId, steveId, "SteveRenamed", 21_000L, baseTime.plusSeconds(1L))).join();
            assertFalse(slower.improved());
            assertEquals(20_000L, slower.storedRecord().bestTimeMillis());
            assertEquals("SteveRenamed", slower.storedRecord().playerName());
            assertEquals(
                    "SteveRenamed",
                    records.find(courseId, steveId).join().orElseThrow().playerName());

            final RecordUpdateResult faster = records.saveIfBetter(new PlayerRecord(
                    courseId, steveId, "Steve", 18_472L, baseTime.plusSeconds(2L))).join();
            assertTrue(faster.improved());
            assertEquals(20_000L, faster.previousBestMillis().orElseThrow());

            records.saveIfBetter(new PlayerRecord(
                    courseId, alexId, "Alex", 19_331L, baseTime.plusSeconds(3L))).join();
            records.saveIfBetter(new PlayerRecord(
                    courseId, bobId, "Bob", 22_004L, baseTime.plusSeconds(4L))).join();

            final List<LeaderboardEntry> top = leaderboard.findTop(courseId, 10).join();
            assertEquals(List.of("Steve", "Alex", "Bob"), top.stream()
                    .map(entry -> entry.record().playerName())
                    .toList());
            assertEquals(OptionalInt.of(2), leaderboard.findRank(courseId, alexId).join());
            assertEquals(OptionalInt.empty(),
                    leaderboard.findRank(courseId, UUID.randomUUID()).join());
        }
    }
}

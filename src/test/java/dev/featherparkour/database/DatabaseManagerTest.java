package dev.featherparkour.database;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.concurrent.CompletionException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class DatabaseManagerTest {
    @TempDir
    Path temporaryDirectory;

    @Test
    void initializesSchemaAndConfinesWorkToNamedThread() {
        final Path databaseFile = this.temporaryDirectory.resolve("featherparkour.db");
        final DatabaseManager database = new DatabaseManager(databaseFile);
        try {
            final DatabaseMetadata metadata = database.initialize().join();

            assertEquals(1, metadata.schemaVersion());
            assertEquals(databaseFile.toAbsolutePath().normalize(), metadata.file());
            assertTrue(database.isReady());

            final String threadName = database.execute(connection ->
                    Thread.currentThread().getName()).join();
            assertTrue(threadName.startsWith("FeatherParkour-IO-"));
        } finally {
            database.close();
        }
        assertFalse(database.isReady());
    }

    @Test
    void migrationsAreIdempotentAcrossReconnects() {
        final Path databaseFile = this.temporaryDirectory.resolve("reconnect.db");

        try (DatabaseManager first = new DatabaseManager(databaseFile)) {
            assertEquals(1, first.initialize().join().schemaVersion());
        }
        try (DatabaseManager second = new DatabaseManager(databaseFile)) {
            assertEquals(1, second.initialize().join().schemaVersion());
        }
    }

    @Test
    void rejectsRepositoryWorkBeforeInitialization() {
        try (DatabaseManager database = new DatabaseManager(
                this.temporaryDirectory.resolve("not-ready.db"))) {
            final CompletionException failure = org.junit.jupiter.api.Assertions.assertThrows(
                    CompletionException.class,
                    () -> database.execute(connection -> 1).join());
            assertTrue(failure.getCause() instanceof IllegalStateException);
        }
    }
}

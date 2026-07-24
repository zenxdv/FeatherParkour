package dev.featherparkour.database;

import java.nio.file.Path;
import java.util.Objects;

/** Details returned after SQLite has connected and all migrations have completed. */
public record DatabaseMetadata(Path file, int schemaVersion) {
    public DatabaseMetadata {
        file = Objects.requireNonNull(file, "file").toAbsolutePath().normalize();
        if (schemaVersion < 0) {
            throw new IllegalArgumentException("schemaVersion must be non-negative");
        }
    }
}

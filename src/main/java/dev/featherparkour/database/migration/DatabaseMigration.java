package dev.featherparkour.database.migration;

import java.sql.Connection;
import java.sql.SQLException;

/** One ordered, transactional SQLite schema migration. */
public interface DatabaseMigration {
    /** Returns the schema version produced by this migration. */
    int version();

    /** Applies this migration to the provided connection. */
    void apply(Connection connection) throws SQLException;
}

package dev.featherparkour.database;

import java.sql.Connection;

/** A unit of work executed against FeatherParkour's thread-confined SQLite connection. */
@FunctionalInterface
public interface DatabaseTask<T> {
    /** Performs the operation on the dedicated FeatherParkour I/O thread. */
    T execute(Connection connection) throws Exception;
}

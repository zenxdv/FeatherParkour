package dev.featherparkour.database.repository;

import java.sql.Connection;
import java.sql.SQLException;

/** Shared transaction utility for SQLite repository implementations. */
final class RepositoryTransactions {
    private RepositoryTransactions() {
    }

    static <T> T run(final Connection connection, final TransactionWork<T> work)
            throws Exception {
        final boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            final T result = work.execute();
            connection.commit();
            return result;
        } catch (Exception exception) {
            try {
                connection.rollback();
            } catch (SQLException rollbackFailure) {
                exception.addSuppressed(rollbackFailure);
            }
            throw exception;
        } finally {
            connection.setAutoCommit(previousAutoCommit);
        }
    }

    @FunctionalInterface
    interface TransactionWork<T> {
        T execute() throws Exception;
    }
}

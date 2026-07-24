package dev.featherparkour.database.migration;

import dev.featherparkour.database.DatabaseException;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Validates and applies ordered SQLite migrations inside individual transactions. */
public final class MigrationManager {
    private final List<DatabaseMigration> migrations;

    public MigrationManager(final List<DatabaseMigration> migrations) {
        Objects.requireNonNull(migrations, "migrations");
        this.migrations = migrations.stream()
                .sorted(Comparator.comparingInt(DatabaseMigration::version))
                .toList();
        validateVersions(this.migrations);
    }

    /** Creates the version table and applies every migration newer than the stored version. */
    public int migrate(final Connection connection) throws SQLException {
        Objects.requireNonNull(connection, "connection");
        ensureVersionTable(connection);

        int currentVersion = readCurrentVersion(connection);
        final int latestVersion = latestVersion();
        if (currentVersion > latestVersion) {
            throw new DatabaseException(
                    "Database schema version " + currentVersion
                            + " is newer than supported version " + latestVersion);
        }

        for (final DatabaseMigration migration : this.migrations) {
            if (migration.version() > currentVersion) {
                applyMigration(connection, migration);
                currentVersion = migration.version();
            }
        }
        return currentVersion;
    }

    /** Returns the latest schema version known by this plugin build. */
    public int latestVersion() {
        return this.migrations.isEmpty()
                ? 0
                : this.migrations.get(this.migrations.size() - 1).version();
    }

    private static void ensureVersionTable(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS schema_version (
                        version INTEGER NOT NULL
                    )
                    """);
            statement.executeUpdate("""
                    INSERT INTO schema_version(version)
                    SELECT 0
                    WHERE NOT EXISTS (SELECT 1 FROM schema_version)
                    """);
        }
    }

    private static int readCurrentVersion(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("SELECT version FROM schema_version")) {
            if (!result.next()) {
                throw new DatabaseException("schema_version did not contain a version row");
            }
            final int version = result.getInt(1);
            if (result.next()) {
                throw new DatabaseException("schema_version contained more than one row");
            }
            return version;
        }
    }

    private static void applyMigration(
            final Connection connection,
            final DatabaseMigration migration) throws SQLException {
        final boolean previousAutoCommit = connection.getAutoCommit();
        connection.setAutoCommit(false);
        try {
            migration.apply(connection);
            try (PreparedStatement statement = connection.prepareStatement(
                    "UPDATE schema_version SET version = ?")) {
                statement.setInt(1, migration.version());
                if (statement.executeUpdate() != 1) {
                    throw new DatabaseException("Could not update schema version");
                }
            }
            connection.commit();
        } catch (SQLException | RuntimeException exception) {
            rollback(connection, exception);
            throw exception;
        } finally {
            connection.setAutoCommit(previousAutoCommit);
        }
    }

    private static void rollback(
            final Connection connection,
            final Exception original) {
        try {
            connection.rollback();
        } catch (SQLException rollbackFailure) {
            original.addSuppressed(rollbackFailure);
        }
    }

    private static void validateVersions(final List<DatabaseMigration> migrations) {
        final Set<Integer> versions = new HashSet<>();
        int expected = 1;
        for (final DatabaseMigration migration : migrations) {
            Objects.requireNonNull(migration, "migration");
            if (migration.version() != expected) {
                throw new IllegalArgumentException(
                        "Migration versions must be contiguous from 1; expected " + expected
                                + " but found " + migration.version());
            }
            if (!versions.add(migration.version())) {
                throw new IllegalArgumentException(
                        "Duplicate database migration version: " + migration.version());
            }
            expected++;
        }
    }
}

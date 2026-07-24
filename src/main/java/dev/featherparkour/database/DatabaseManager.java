package dev.featherparkour.database;

import dev.featherparkour.database.migration.MigrationManager;
import dev.featherparkour.database.migration.V1InitialSchemaMigration;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Owns FeatherParkour's single SQLite connection and confines it to one dedicated I/O thread.
 */
public final class DatabaseManager implements AutoCloseable {
    private static final Duration DEFAULT_CLOSE_TIMEOUT = Duration.ofSeconds(5L);

    private final Path databaseFile;
    private final MigrationManager migrationManager;
    private final ExecutorService executor;
    private final AtomicReference<State> state = new AtomicReference<>(State.NEW);
    private Connection connection;

    public DatabaseManager(final Path databaseFile) {
        this(
                databaseFile,
                new MigrationManager(List.of(new V1InitialSchemaMigration())),
                Executors.newSingleThreadExecutor(new NamedThreadFactory("FeatherParkour-IO")));
    }

    DatabaseManager(
            final Path databaseFile,
            final MigrationManager migrationManager,
            final ExecutorService executor) {
        this.databaseFile = Objects.requireNonNull(databaseFile, "databaseFile")
                .toAbsolutePath()
                .normalize();
        this.migrationManager = Objects.requireNonNull(migrationManager, "migrationManager");
        this.executor = Objects.requireNonNull(executor, "executor");
    }

    /** Opens SQLite and applies all pending migrations without blocking the caller. */
    public CompletableFuture<DatabaseMetadata> initialize() {
        if (!this.state.compareAndSet(State.NEW, State.STARTING)) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Database initialization requested while in state " + this.state.get()));
        }

        return submitInternal(() -> {
            try {
                final Path parent = this.databaseFile.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Class.forName("org.sqlite.JDBC");

                final Connection candidate = DriverManager.getConnection(
                        "jdbc:sqlite:" + this.databaseFile);
                try {
                    configureConnection(candidate);
                    final int schemaVersion = this.migrationManager.migrate(candidate);
                    this.connection = candidate;
                    if (!this.state.compareAndSet(State.STARTING, State.READY)) {
                        this.connection = null;
                        throw new IllegalStateException(
                                "Database closed before initialization completed");
                    }
                    return new DatabaseMetadata(this.databaseFile, schemaVersion);
                } catch (Exception exception) {
                    candidate.close();
                    throw exception;
                }
            } catch (ClassNotFoundException exception) {
                this.state.set(State.FAILED);
                throw new DatabaseException(
                        "SQLite JDBC driver was not available from the Paper runtime", exception);
            } catch (IOException | SQLException exception) {
                this.state.set(State.FAILED);
                throw new DatabaseException("Could not initialize SQLite", exception);
            } catch (RuntimeException exception) {
                if (this.state.get() == State.STARTING) {
                    this.state.set(State.FAILED);
                }
                throw exception;
            }
        });
    }

    /** Executes database work asynchronously on the connection-owning I/O thread. */
    public <T> CompletableFuture<T> execute(final DatabaseTask<T> task) {
        Objects.requireNonNull(task, "task");
        if (this.state.get() != State.READY) {
            return CompletableFuture.failedFuture(new IllegalStateException(
                    "Database is not ready; current state is " + this.state.get()));
        }

        return submitInternal(() -> {
            final Connection activeConnection = this.connection;
            if (activeConnection == null || activeConnection.isClosed()) {
                throw new DatabaseException("SQLite connection is not available");
            }
            try {
                return task.execute(activeConnection);
            } catch (DatabaseException exception) {
                throw exception;
            } catch (Exception exception) {
                throw new DatabaseException("Asynchronous database operation failed", exception);
            }
        });
    }

    /** Returns whether repositories may currently accept operations. */
    public boolean isReady() {
        return this.state.get() == State.READY;
    }

    /** Returns the normalized database path without touching SQLite. */
    public Path databaseFile() {
        return this.databaseFile;
    }

    @Override
    public void close() {
        close(DEFAULT_CLOSE_TIMEOUT);
    }

    /** Stops accepting work, drains queued tasks, and closes SQLite within a bounded timeout. */
    public void close(final Duration timeout) {
        Objects.requireNonNull(timeout, "timeout");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("timeout must be positive");
        }

        final State previous = this.state.getAndSet(State.CLOSING);
        if (previous == State.CLOSED || previous == State.CLOSING) {
            return;
        }

        final CompletableFuture<Void> closeFuture;
        try {
            closeFuture = submitInternal(() -> {
                closeConnection();
                return null;
            });
        } catch (RejectedExecutionException exception) {
            closeConnectionQuietly();
            this.state.set(State.CLOSED);
            return;
        }

        this.executor.shutdown();
        try {
            closeFuture.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
            if (!this.executor.awaitTermination(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
                this.executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            this.executor.shutdownNow();
        } catch (TimeoutException exception) {
            this.executor.shutdownNow();
        } catch (java.util.concurrent.ExecutionException exception) {
            this.executor.shutdownNow();
        } finally {
            this.state.set(State.CLOSED);
        }
    }

    private <T> CompletableFuture<T> submitInternal(final ThrowingSupplier<T> task) {
        try {
            return CompletableFuture.supplyAsync(() -> {
                try {
                    return task.get();
                } catch (RuntimeException exception) {
                    throw exception;
                } catch (Exception exception) {
                    throw new CompletionException(exception);
                }
            }, this.executor);
        } catch (RejectedExecutionException exception) {
            return CompletableFuture.failedFuture(exception);
        }
    }

    private static void configureConnection(final Connection connection) throws SQLException {
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA journal_mode = WAL");
            statement.execute("PRAGMA busy_timeout = 5000");
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA synchronous = FULL");
        }

        try (Statement statement = connection.createStatement();
                ResultSet result = statement.executeQuery("PRAGMA foreign_keys")) {
            if (!result.next() || result.getInt(1) != 1) {
                throw new DatabaseException("SQLite foreign-key enforcement could not be enabled");
            }
        }
    }

    private void closeConnection() throws SQLException {
        if (this.connection != null) {
            this.connection.close();
            this.connection = null;
        }
    }

    private void closeConnectionQuietly() {
        try {
            closeConnection();
        } catch (SQLException ignored) {
            // Best effort during a rejected shutdown path.
        }
    }

    @FunctionalInterface
    private interface ThrowingSupplier<T> {
        T get() throws Exception;
    }

    private enum State {
        NEW,
        STARTING,
        READY,
        FAILED,
        CLOSING,
        CLOSED
    }
}

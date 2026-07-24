package dev.featherparkour.record;

import dev.featherparkour.bootstrap.MainThreadExecutor;
import dev.featherparkour.config.ConfigManager;
import dev.featherparkour.course.Course;
import dev.featherparkour.database.repository.LeaderboardRepository;
import dev.featherparkour.database.repository.RecordRepository;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.IntSupplier;

/** Coordinates asynchronous records, ranked caches, and synchronous player statistics. */
public final class LeaderboardService implements AutoCloseable {
    private final RecordRepository records;
    private final LeaderboardRepository leaderboards;
    private final IntSupplier leaderboardSize;
    private final MainThreadExecutor mainThread;
    private final Map<UUID, List<LeaderboardEntry>> topCache = new ConcurrentHashMap<>();
    private final Map<PlayerCourseKey, PlayerStats> playerCache = new ConcurrentHashMap<>();
    private final List<LeaderboardChangeListener> listeners = new CopyOnWriteArrayList<>();
    private volatile boolean closed;

    public LeaderboardService(
            final RecordRepository records,
            final LeaderboardRepository leaderboards,
            final ConfigManager configManager,
            final MainThreadExecutor mainThread) {
        this(
                records,
                leaderboards,
                () -> Objects.requireNonNull(configManager, "configManager")
                        .snapshot()
                        .pluginConfig()
                        .leaderboardSize(),
                mainThread);
    }

    LeaderboardService(
            final RecordRepository records,
            final LeaderboardRepository leaderboards,
            final IntSupplier leaderboardSize,
            final MainThreadExecutor mainThread) {
        this.records = Objects.requireNonNull(records, "records");
        this.leaderboards = Objects.requireNonNull(leaderboards, "leaderboards");
        this.leaderboardSize = Objects.requireNonNull(leaderboardSize, "leaderboardSize");
        this.mainThread = Objects.requireNonNull(mainThread, "mainThread");
    }

    /** Preloads top entries for courses with configured leaderboard locations. */
    public CompletableFuture<Void> initialize(final Collection<Course> courses) {
        Objects.requireNonNull(courses, "courses");
        final List<CompletableFuture<List<LeaderboardEntry>>> loads = courses.stream()
                .filter(course -> course.leaderboard().isPresent())
                .map(course -> refresh(course.id()))
                .toList();
        return CompletableFuture.allOf(loads.toArray(CompletableFuture[]::new));
    }

    /** Registers a listener notified on the main thread. */
    public void addChangeListener(final LeaderboardChangeListener listener) {
        this.listeners.add(Objects.requireNonNull(listener, "listener"));
    }

    /** Returns cached entries or asynchronously loads them when absent. */
    public CompletableFuture<List<LeaderboardEntry>> top(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        final List<LeaderboardEntry> cached = this.topCache.get(courseId);
        if (cached != null) {
            return CompletableFuture.completedFuture(cached);
        }
        return refresh(courseId);
    }

    /** Reloads one leaderboard from SQLite and swaps its cache on the main thread. */
    public CompletableFuture<List<LeaderboardEntry>> refresh(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        ensureOpen();
        final int limit = configuredLimit();
        final CompletableFuture<List<LeaderboardEntry>> result = new CompletableFuture<>();
        this.leaderboards.findTop(courseId, limit).whenComplete((entries, failure) ->
                this.mainThread.execute(() -> {
                    if (failure != null) {
                        result.completeExceptionally(failure);
                        return;
                    }
                    final List<LeaderboardEntry> snapshot = List.copyOf(entries);
                    this.topCache.put(courseId, snapshot);
                    notifyListeners(courseId, snapshot);
                    result.complete(snapshot);
                }));
        return result;
    }

    /** Atomically saves a finish, refreshes ranking data, and completes on the main thread. */
    public CompletableFuture<RecordCompletion> recordFinish(
            final UUID courseId,
            final UUID playerId,
            final String playerName,
            final long elapsedMillis) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(playerId, "playerId");
        Objects.requireNonNull(playerName, "playerName");
        ensureOpen();

        final PlayerRecord candidate = new PlayerRecord(
                courseId,
                playerId,
                playerName,
                elapsedMillis,
                Instant.now());
        final int limit = configuredLimit();
        final CompletableFuture<RecordCompletion> databaseWork = this.records
                .saveIfBetter(candidate)
                .thenCompose(update -> this.leaderboards.findTop(courseId, limit)
                        .thenCombine(
                                this.leaderboards.findRank(courseId, playerId),
                                (top, rank) -> new RecordCompletion(update, rank, top)));

        final CompletableFuture<RecordCompletion> result = new CompletableFuture<>();
        databaseWork.whenComplete((completion, failure) -> this.mainThread.execute(() -> {
            if (failure != null) {
                result.completeExceptionally(failure);
                return;
            }
            final List<LeaderboardEntry> snapshot = List.copyOf(completion.top());
            this.topCache.put(courseId, snapshot);
            if (completion.update().improved()) {
                invalidateCourseRanks(courseId);
            }
            this.playerCache.put(
                    new PlayerCourseKey(courseId, playerId),
                    new PlayerStats(
                            Optional.of(completion.update().storedRecord()),
                            completion.rank()));
            if (completion.update().improved()) {
                notifyListeners(courseId, snapshot);
            }
            result.complete(new RecordCompletion(
                    completion.update(),
                    completion.rank(),
                    snapshot));
        }));
        return result;
    }

    /** Warms personal-best and rank data without blocking a course start. */
    public CompletableFuture<PlayerStats> warmPlayer(
            final UUID courseId,
            final UUID playerId) {
        Objects.requireNonNull(courseId, "courseId");
        Objects.requireNonNull(playerId, "playerId");
        ensureOpen();
        final CompletableFuture<PlayerStats> query = this.records.find(courseId, playerId)
                .thenCombine(
                        this.leaderboards.findRank(courseId, playerId),
                        PlayerStats::new);
        return query.thenApply(stats -> {
            this.playerCache.put(new PlayerCourseKey(courseId, playerId), stats);
            return stats;
        });
    }

    /** Returns a cached personal best for synchronous UI integrations. */
    public Optional<PlayerRecord> cachedBest(final UUID courseId, final UUID playerId) {
        return cachedStats(courseId, playerId).best();
    }

    /** Returns a cached rank for synchronous UI integrations. */
    public OptionalInt cachedRank(final UUID courseId, final UUID playerId) {
        return cachedStats(courseId, playerId).rank();
    }

    /** Returns a snapshot of currently cached top entries. */
    public List<LeaderboardEntry> cachedTop(final UUID courseId) {
        return this.topCache.getOrDefault(
                Objects.requireNonNull(courseId, "courseId"),
                List.of());
    }

    /** Removes all cached state belonging to a deleted course. */
    public void removeCourse(final UUID courseId) {
        Objects.requireNonNull(courseId, "courseId");
        this.topCache.remove(courseId);
        this.playerCache.keySet().removeIf(key -> key.courseId().equals(courseId));
    }

    @Override
    public void close() {
        this.closed = true;
        this.listeners.clear();
        this.topCache.clear();
        this.playerCache.clear();
    }

    private int configuredLimit() {
        final int limit = this.leaderboardSize.getAsInt();
        if (limit < 1 || limit > 100) {
            throw new IllegalStateException("Leaderboard size must be between 1 and 100");
        }
        return limit;
    }

    private void invalidateCourseRanks(final UUID courseId) {
        this.playerCache.replaceAll((key, stats) -> key.courseId().equals(courseId)
                ? new PlayerStats(stats.best(), OptionalInt.empty())
                : stats);
    }

    private PlayerStats cachedStats(final UUID courseId, final UUID playerId) {
        return this.playerCache.getOrDefault(
                new PlayerCourseKey(courseId, playerId),
                PlayerStats.empty());
    }

    private void notifyListeners(
            final UUID courseId,
            final List<LeaderboardEntry> entries) {
        for (final LeaderboardChangeListener listener : this.listeners) {
            listener.leaderboardChanged(courseId, entries);
        }
    }

    private void ensureOpen() {
        if (this.closed) {
            throw new IllegalStateException("LeaderboardService is closed");
        }
    }
}

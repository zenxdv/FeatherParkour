# Changelog

All notable changes to FeatherParkour will be documented here.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/), and the project uses semantic versioning.

## [1.0.0] - 2026-07-24

### Added

- Native `paper-plugin.yml` metadata with explicit optional dependency classpath access.
- Configurable action-bar run HUD showing course, live time, personal best, and checkpoint progress.
- Configurable start, finish, and failure titles, sounds, and particles.
- Shared MiniMessage prefix and fully styled default language file.
- `/parkour list`, `/parkour info <course>`, and `/parkour stats <course>` quality-of-life commands.
- `/parkour hologram status`, `refresh`, and `rebuild` integration diagnostics.
- Provider verification that confirms a hologram was actually registered before reporting success.
- FancyHolograms adapters for the stable and current API package families.
- DecentHolograms DHAPI creation, line, movement, and removal fallbacks.
- Active-attempt-only integrity checks for invalid gamemodes, flight, teleports, vehicles, elytra, and extreme movement.
- Configurable movement strike tolerance and optional staff notifications.
- Public read-only `FeatherParkourApi` service.
- `ParkourStartEvent`, `ParkourCheckpointEvent`, `ParkourFinishEvent`, `ParkourRecordEvent`, `ParkourFailEvent`, and `ParkourIntegrityEvent`.
- Additional PlaceholderAPI values for checkpoint progress, status, and raw millisecond times.

### Changed

- Promoted the project from development snapshots to the initial `1.0.0` public release.
- Switched plugin classification from the Bukkit descriptor to Paper's native plugin descriptor.
- Kept all Paper, FancyHolograms, DecentHolograms, and PlaceholderAPI dependencies compile-only or optional.
- Consolidated HUD updates into one task that exists only while at least one run is active.
- Expanded safe reloads to refresh HUD formatting and leaderboard holograms.
- Startup logging now reports both the selected hologram provider and adapter family.
- Integrity violations invalidate only the active run and never cancel normal SMP actions.

### Fixed

- Replaced the previous FancyHolograms adapter that could detect the plugin without successfully registering a display.
- Added explicit FancyHolograms manager registration and update calls after hologram construction.
- Added verification and automatic DecentHolograms fallback when FancyHolograms fails.
- Removed redundant startup leaderboard refreshes and player-join-wide hologram database refreshes.
- Hardened DecentHolograms movement and deletion compatibility across API variants.
- Prevented HUD shutdown from clearing unrelated players' action bars.
- Blocked ranked starts from already-invalid creative, spectator, or flight states when configured.
- Kept placeholder and rank caches synchronized on every run-ending and record-changing path.

## [0.4.0] - 2026-07-24

### Added

- Playable active-run engine for exact registered start, checkpoint, and finish triggers.
- Monotonic nanosecond timers without scheduled per-player counters.
- Ordered checkpoint progress and latest safe recovery location tracking.
- Configurable fall recovery, course-start recovery, attempt cancellation, and timer reset behavior.
- `/parkour restart` and `/parkour leave` player commands.
- Optional checkpoint particle and sound playback using modern Paper registries.
- Dynamic movement-listener registration while at least one parkour run is active.
- Cleanup for disconnects, deaths, world changes, course changes, and plugin shutdown.
- Time formatting with configurable hours, minutes, seconds, and milliseconds tokens.
- Unit tests for ordered checkpoints, finishing, timer restart, active-listener counts, and formatting.

### Changed

- Bumped the development version to `0.4.0-SNAPSHOT`.
- Default checkpoint effect identifiers now use namespaced Minecraft registry keys.
- Course edits and deletions now end active attempts using the affected course snapshot.

### Fixed

- Active-only listeners are unregistered after the final run ends, including during shutdown.
- Repeated activation of the same start plate is briefly debounced.
- Recovery teleports clear accumulated fall distance without changing health or other survival state.

## [0.3.0] - 2026-07-24

### Added

- Immutable `CourseManager` cache with asynchronous database-first mutations.
- Constant-time global trigger index keyed by world UUID and exact block coordinates.
- Global conflict validation preventing one plate from representing multiple parkour actions.
- Native Brigadier commands for creating and deleting courses.
- Commands for setting start and finish plates and adding or removing ordered checkpoints.
- Commands for creating and removing leaderboard locations.
- Per-course setting commands for failure, teleport, checkpoint effect, and integrity behavior.
- Cached course-name suggestions, including quoted names containing spaces.
- Pressure-plate-only administrator selection at the player's feet, below the player, or within five blocks of their crosshair.
- Automatic merging of newly introduced defaults into existing configuration files.
- Unit tests for immutable course editors, trigger indexing, cache mutation, and duplicate-name behavior.

### Changed

- Plugin startup now reaches `READY` only after both SQLite and the course cache finish initializing.
- Startup logging now reports loaded course and trigger counts.

### Fixed

- Moved course-cache initialization back to Paper's main thread after asynchronous SQLite startup.
- Invalid enum setting values now return a localized command error instead of failing silently.
- Existing configuration files are no longer rewritten when no defaults are missing.

## [0.2.0] - 2026-07-24

### Added

- Immutable course, checkpoint, world, position, settings, leaderboard, and record models.
- Dedicated single-threaded `FeatherParkour-IO` executor.
- SQLite initialization, schema migration support, and version 1 schema.
- Asynchronous course, record, and leaderboard repository interfaces and implementations.
- Atomic personal-best updates and deterministic leaderboard ranking queries.
- Integration tests for migrations, persistence round trips, cascade deletion, records, and rankings.

### Changed

- Plugin startup waits asynchronously for SQLite before entering the ready state.
- Plugin shutdown drains submitted database work before closing SQLite.

## [0.1.0] - 2026-07-24

### Added

- Initial Gradle project targeting Paper 26.1.2 and Java 25.
- Plugin lifecycle state controller and service container.
- Validated immutable configuration snapshots.
- Transactional `config.yml` and `lang.yml` reload behavior.
- MiniMessage-based message service.
- Native Paper Brigadier `/parkour` and `/parkour reload` commands.
- JUnit tests, Checkstyle, source and Javadoc JAR tasks.
- GitHub Actions Java 25 build workflow.
- Windows bootstrap build script with Gradle checksum verification.

### Fixed

- Added the JUnit Platform launcher to the test runtime classpath for Gradle 9.6.1.
- Made plugin resource expansion and JAR metadata compatible with Gradle configuration cache.

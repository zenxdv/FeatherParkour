# FeatherParkour

**Lightweight parkour plugin for modern Paper servers.**

FeatherParkour is a production-oriented, survival-safe parkour plugin originally made for my private smp. Players can step onto a registered pressure plate, complete a course with their normal inventory and player state, and compete for persistent personal bests without entering a separate minigame mode.

## Release status

This repository contains the **FeatherParkour 1.0.0 initial public release**.

Core features:

- Native Paper plugin descriptor and Paper lifecycle Brigadier commands
- Paper 26.1+ and Java 25 only
- Unlimited courses and ordered checkpoints
- Exact registered-block triggers that do not cancel vanilla pressure-plate behavior
- Monotonic run timing based on `System.nanoTime()`
- Configurable fall recovery and restart behavior
- Asynchronous SQLite persistence on one dedicated I/O thread
- Persistent personal bests, ranks, achievement dates, and top leaderboards
- Optional FancyHolograms and DecentHolograms integrations
- Optional PlaceholderAPI expansion
- Configurable action-bar timer, titles, sounds, particles, messages, and prefix
- Active-attempt-only integrity checks with conservative defaults
- Public read-only API and cancellable lifecycle events
- Native tab completion and administration diagnostics

## SMP safety

FeatherParkour never:

- Clears or changes inventory or armor
- Gives or removes items
- Changes gamemode automatically
- Modifies XP, hunger, health, or potion effects
- Cancels normal pressure-plate or redstone behavior
- Monitors movement outside active parkour attempts
- Prevents normal teleporting, flight, vehicles, or elytra use

An integrity violation invalidates only the active ranked attempt. It does not cancel the underlying survival action.

## Requirements

- Paper 26.1 or newer
- Java 25

Optional integrations:

- FancyHolograms
- DecentHolograms
- PlaceholderAPI

FeatherParkour works without any optional plugin. When both hologram plugins are installed, FancyHolograms is preferred and DecentHolograms is the automatic fallback.

## Build on Windows 11

Make sure Java 25 is active:

```bat
java -version
```

Then run:

```bat
build.bat
```

The script downloads and verifies Gradle 9.6.1, then runs the complete build, tests, and Checkstyle checks.

The release JAR is written to:

```text
build\libs\FeatherParkour-1.0.0.jar
```

Do not install the `-sources` or `-javadoc` JARs as server plugins.

## Installation and upgrade

1. Stop the Paper server.
2. Back up `plugins/FeatherParkour/featherparkour.db`.
3. Remove the old FeatherParkour JAR so only one version remains.
4. Copy `FeatherParkour-1.0.0.jar` into `plugins`.
5. Install any optional integrations you want.
6. Start the server.
7. Confirm the startup log reports course and trigger counts, the selected hologram adapter, and PlaceholderAPI status.

The database remains on schema version 1 and is compatible with the earlier development builds. Missing `config.yml` and `lang.yml` values are merged automatically without replacing existing custom values.

Because 1.0 uses `paper-plugin.yml`, Paper should classify FeatherParkour as a Paper plugin rather than a Bukkit/Spigot plugin.

## Quick start

Course names containing spaces must be quoted.

```text
/parkour create TestCourse
/parkour setstart TestCourse
/parkour checkpoint add TestCourse
/parkour setfinish TestCourse
/parkour setting TestCourse fail-height 40
/parkour leaderboard create TestCourse
```

For start, finish, and checkpoint commands, stand on an existing pressure plate or look directly at one within five blocks. FeatherParkour stores only that exact block. It never places, changes, or cancels the plate.

Switch to normal gameplay and step on the start plate. Reach checkpoints in creation order, then step on the finish plate.

## Player experience

During an active run, the default action bar shows:

```text
Course • current time • personal best • checkpoint progress
```

The HUD uses one shared scheduled task and exists only while at least one run is active. Start, checkpoint, failure, and finish feedback can use configurable messages, sounds, particles, and titles.

Player commands:

```text
/parkour help
/parkour list
/parkour info <course>
/parkour stats <course>
/parkour top <course>
/parkour restart
/parkour leave
```

The alias `/pk` is registered for every command.

## Course administration

```text
/parkour create <course>
/parkour delete <course>
/parkour setstart <course>
/parkour setfinish <course>
/parkour checkpoint add <course>
/parkour checkpoint remove <course>
/parkour leaderboard create <course>
/parkour leaderboard remove <course>
```

Per-course settings:

```text
/parkour setting <course> fail-height <y>
/parkour setting <course> fall-recovery <true|false>
/parkour setting <course> reset-timer-on-fail <true|false>
/parkour setting <course> fail-behavior <latest-checkpoint|course-start|end-attempt|none>
/parkour setting <course> teleport-behavior <reset-velocity|preserve-velocity>
/parkour setting <course> checkpoint-particles <true|false>
/parkour setting <course> checkpoint-sounds <true|false>
/parkour setting <course> integrity <true|false>
```

Checkpoint removal removes the latest checkpoint so numbering remains contiguous.

## Records and leaderboards

A valid finish is saved asynchronously. FeatherParkour stores one fastest record per player and course:

- Player UUID
- Latest player name
- Best time
- Date achieved

Ranking order is deterministic:

1. Lowest completion time
2. Earliest achievement date
3. Player UUID as the final tie-breaker

Use:

```text
/parkour top <course>
/parkour stats <course>
```

## Hologram integration

Provider priority:

1. FancyHolograms
2. DecentHolograms
3. No-op provider

Create a leaderboard display at your current location:

```text
/parkour leaderboard create <course>
```

Holograms are nonpersistent provider objects rebuilt from FeatherParkour's database. They update after personal-best changes, course edits, relevant world loads, and safe configuration reloads.

Diagnostics:

```text
/parkour hologram status
/parkour hologram refresh
/parkour hologram refresh <course>
/parkour hologram rebuild
```

`status` reports the selected provider, adapter family, configured display count, successfully rendered count, and the latest integration failure. A provider failure never disables course gameplay. FancyHolograms failures fall back to DecentHolograms when it is available.

Hologram text and display options are configured under `leaderboard.hologram` in `config.yml`.

## PlaceholderAPI

The built-in expansion registers automatically when PlaceholderAPI is installed.

```text
%featherparkour_best%
%featherparkour_rank%
%featherparkour_time%
%featherparkour_course%
%featherparkour_checkpoint%
%featherparkour_checkpoints%
%featherparkour_status%
%featherparkour_best_ms%
%featherparkour_time_ms%
```

Placeholders use the player's active course as context and never query SQLite directly. Missing values return `-`.

## Integrity system

Integrity checks run only while a player has an active course attempt and only when both the global and course-specific setting are enabled.

Configurable checks include:

- Creative or spectator mode
- Player flight
- External teleports
- Vehicle use
- Elytra use
- Extremely large movement deltas with strike tolerance

The system does not act as a full anti-cheat. It invalidates the run, fires `ParkourIntegrityEvent`, and optionally notifies staff with `featherparkour.notify`.

## Configuration

`config.yml` controls:

- Leaderboard size and hologram text
- Fail and teleport behavior defaults
- Checkpoint sounds and particles
- Action-bar HUD and update interval
- Start, finish, and failure cues
- Integrity checks and thresholds
- Time formatting

`lang.yml` controls every user-facing chat message and the shared MiniMessage prefix.

`/parkour reload` validates and atomically swaps both files. Invalid configuration leaves the previous snapshot active.

## Permissions

```text
featherparkour.use
featherparkour.admin
featherparkour.reload
featherparkour.notify
featherparkour.admin.hologram
```

`featherparkour.use` defaults to everyone. Administrative permissions default to server operators.

## Developer API

FeatherParkour registers a read-only service through Bukkit's service manager:

```java
RegisteredServiceProvider<FeatherParkourApi> registration =
        Bukkit.getServicesManager().getRegistration(FeatherParkourApi.class);

if (registration != null) {
    FeatherParkourApi api = registration.getProvider();
}
```

Available snapshots:

- Loaded courses
- Case-insensitive course lookup
- Active player run
- Running-state check

Events:

- `ParkourStartEvent`
- `ParkourCheckpointEvent`
- `ParkourFinishEvent`
- `ParkourRecordEvent`
- `ParkourFailEvent`
- `ParkourIntegrityEvent`

Start and checkpoint events are cancellable. Events are fired on Paper's main server thread.

## Performance and threading

SQLite is stored at:

```text
plugins/FeatherParkour/featherparkour.db
```

All database operations use one thread-confined connection on the dedicated `FeatherParkour-IO` executor. Bukkit and Paper objects remain on the server thread.

When no runs are active:

- No movement listener is registered
- No HUD timer task runs
- No integrity movement calculations run
- No database polling occurs

The permanent pressure-plate listener performs one constant-time lookup for physical interactions and ignores every unregistered location.

## License

FeatherParkour is licensed under the MIT License.

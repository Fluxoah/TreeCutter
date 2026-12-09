# Changelog

## 3.1.2 - 2026-12-09

### Fixed

- Vines, ladders, signs, torches, and other blocks attached to felled logs or leaves now break with the tree instead of staying in the air. Log and leaf removal now applies vanilla block physics.
- The update checker strips server build metadata such as `26.3.build.30` before querying Modrinth, so releases published for `26.3` are found instead of reporting no compatible release.

## 3.1.1 - 2026-12-06

### Fixed

- Compatibility workflow resolves the configured `1.21.8` pin again, so the version-resolution job and the server matrix run on every push and pull request.
- Version range builds use JDK 21, matching the `--release 21` bytecode target.
- Felling in creative mode drops the same loot survival felling would instead of silently deleting the blocks; creative felling still never charges tool durability.
- Felled leaves drop their natural hand-break loot (saplings, sticks, apples, and the like) instead of dropping nothing.
- Felling no longer leaves a cut tree's canopy standing when a second tree grows next to it. A scanned leaf now falls unless a surviving log is closer to it than the felled tree's own logs, instead of any log within the six-block support radius vetoing the whole canopy.
- Placed-log tracking untracks logs removed by explosions, fire, pistons, and `setblock` / `fill ... air`, and drops stale entries when a tracked location no longer holds a log.
- `/fill` log tracking schedules one task per chunk instead of one task per block.
- Folia log breaking reads each block's type inside its own region task.
- `confirmation-time-seconds`, `cooldown-seconds`, `max-tree-size`, and tree-detection values are clamped to sane minimums.

### Added

- `drops.creative-drops` (default `true`) controls whether creative-mode felling drops loot; set it to `false` to restore drop-free creative cuts. Existing configs get the key on the next load.

### Changed

- Supported Minecraft versions are documented as `1.21.x` through `26.x`; Minecraft 1.20 and older are not supported.
- The documented build requirement is JDK 21 (Gradle 9.2.0 unchanged).

## 3.1.0 - 2026-11-29

Minor release. Adds compatibility verification, new admin commands, scheduler improvements, and correctness fixes. The plugin name, single versioned jar name, and `api-version: '1.21'` are unchanged.

### Added

- Cross-platform compatibility workflow for Paper, Purpur, Spigot, and Folia using pinned official builds and checksums.
- Bukkit API compile baseline against `spigot-api:1.21.1`.
- JUnit 5 and MockBukkit tests for plugin lifecycle, commands, permissions, configuration persistence, listeners, command visibility, and tree-break statistics.
- `/tcadmin server [on|off]` and `/tcadmin status [player]` with dedicated permissions and tab completion.
- Folia-aware scheduler adapters for region-aware log and leaf work.
- Runtime action-bar support with Paper/Spigot reflection and chat fallback.
- Gameplay clip embedded in the README.

### Changed

- Plugin version is now defined once by `pluginVersion` in `gradle.properties`, validated as SemVer by `build.gradle`, and rendered into `plugin.yml`.
- README documents versioning, releases, compatibility testing, and required status checks.
- Build output continues to be the single `build/libs/TreeCutter-<version>.jar`; stale libraries and legacy subproject output are pruned.

### Fixed

- Tool durability now resolves `unbreaking` through its namespaced key instead of relying on deprecated enum lookup.
- Cooldown is rolled back when no logs are broken, and statistics are recorded only after confirmed successful breaks.
- Scheduled leaf removal rechecks block identity and nearby logs before removing a leaf.
- Command-placed log tracking ignores cancelled `setblock` / `fill` events and runs as a monitor listener.
- Configuration and player-state collections are concurrency-safe; state writes are synchronized and `/tcadmin reload` runs through the global scheduler.
- Update checker logs a clear message when no compatible Modrinth release is found.
- Broken Paper, Purpur, and Modrinth banner images in the README were replaced with standard-style Platform and Modrinth badges.
- Compatibility workflow now invokes shell scripts with `bash`, and all scripts are executable, preventing GitHub Actions permission failures.

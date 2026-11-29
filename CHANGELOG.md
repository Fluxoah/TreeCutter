# Changelog

TreeCutter versions use `MAJOR.MINOR.PATCH`, with optional `-prerelease` and `+build` suffixes.

## 3.1.0 - 2026-11-29

Minor release. Adds compatibility verification, new admin commands, scheduler improvements, and correctness fixes. The plugin name, single universal jar name, and `api-version: '1.20'` are unchanged.

### Added

- Cross-platform compatibility workflow for Paper, Purpur, Spigot, and Folia using pinned official builds and checksums.
- Bukkit API compile baseline against `spigot-api:1.20.1`.
- JUnit 5 and MockBukkit tests for plugin lifecycle, commands, permissions, configuration persistence, listeners, command visibility, and tree-break statistics.
- `/tcadmin server [on|off]` and `/tcadmin status [player]` with dedicated permissions and tab completion.
- Folia-aware scheduler adapters for region-aware log and leaf work.
- Runtime action-bar support with Paper/Spigot reflection and chat fallback.
- Gameplay clip embedded in the README.

### Changed

- Plugin version is now defined once by `pluginVersion` in `gradle.properties`, validated as SemVer by `build.gradle`, and rendered into `plugin.yml`.
- README documents versioning, releases, compatibility testing, and required status checks.
- Build output continues to be the single `build/libs/TreeCutter-universal.jar`; stale libraries and legacy subproject output are pruned.

### Fixed

- Tool durability now resolves `unbreaking` through its namespaced key instead of relying on deprecated enum lookup.
- Cooldown is rolled back when no logs are broken, and statistics are recorded only after confirmed successful breaks.
- Scheduled leaf removal rechecks block identity and nearby logs before removing a leaf.
- Command-placed log tracking ignores cancelled `setblock` / `fill` events and runs as a monitor listener.
- Configuration and player-state collections are concurrency-safe; state writes are synchronized and `/tcadmin reload` runs through the global scheduler.
- Update checker logs a clear message when no compatible Modrinth release is found.
- Broken Paper, Purpur, and Modrinth banner images in the README were replaced with standard-style Platform and Modrinth badges.
- Compatibility workflow now invokes shell scripts with `bash`, and all scripts are executable, preventing GitHub Actions permission failures.

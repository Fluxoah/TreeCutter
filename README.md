<div align="center">

# TreeCutter

[![Modrinth version](https://img.shields.io/modrinth/v/tree-cutter%2B)](https://modrinth.com/plugin/tree-cutter+/versions)
[![Modrinth downloads](https://img.shields.io/modrinth/dt/tree-cutter%2B)](https://modrinth.com/plugin/tree-cutter+)
[![Java 21](https://img.shields.io/badge/Java-21-orange.svg)](build.gradle)
[![License: CC BY-NC 4.0](https://img.shields.io/badge/license-CC%20BY--NC%204.0-blue.svg)](LICENSE)

TreeCutter fells connected trees when a player sneaks and breaks a log. It handles tool durability, drops, cooldowns, blacklists, statistics, optional WorldGuard checks, and PlaceholderAPI placeholders in one jar.

[Modrinth](https://modrinth.com/plugin/tree-cutter+) · [Source](https://github.com/Fluxoah/TreeCutter) · [Report a bug](https://github.com/Fluxoah/TreeCutter/issues)

<video src="treecutter-demo.mp4" controls playsinline width="720"></video>

[Watch or download the demo](treecutter-demo.mp4)

</div>

---

## Contents

- [Overview](#overview)
- [Features](#features)
- [Requirements and dependencies](#requirements-and-dependencies)
- [Installation](#installation)
- [Build from source](#build-from-source)
- [Usage](#usage)
- [Commands](#commands)
- [Permissions](#permissions)
- [Configuration](#configuration)
- [Hooks, stats, and placeholders](#hooks-stats-and-placeholders)
- [Compatibility notes](#compatibility-notes)
- [Compatibility testing](#compatibility-testing)
- [Versioning](#versioning)
- [Releases](#releases)
- [Project structure](#project-structure)
- [License](#license)

---

## Overview

TreeCutter is a Bukkit/Paper-family server plugin. A player with `treecutter.use` crouches and breaks a configured log; the plugin scans connected logs, cancels the original break, and removes the scanned blocks through the server scheduler. Leaves are collected during the same scan and removed only after every scanned log was actually broken.

The jar is a single artifact: `TreeCutter-<version>.jar`. All compile-time dependencies are `compileOnly`, so the server supplies the Bukkit/Paper API and optional plugins supply integrations.

Plugin metadata name: `Tree_Cutter`. Main class: `org.Fluxoah.treeCutter.TreeCutter`.

---

## Features

- Sneak-and-break tree felling with configurable log and leaf materials.
- Connected-log scanning with size and horizontal-spread limits.
- Optional axe requirement and per-player cooldown.
- Tool durability handling with modeled Unbreaking; unbreakable and non-damageable tools are not damaged.
- Second-break confirmation when a cut is likely to destroy the tool.
- Configurable drops, vanilla-style drops, and leaf drops.
- Optional removal of configured leaves after a full cut; leaves never consume tool durability.
- Vines, ladders, signs, torches, and other blocks attached to felled logs or leaves break with the tree.
- Detection of player-placed logs and logs placed by parsed `setblock` / `fill` commands.
- Global enable switch, per-player toggles, and UUID-based blacklist.
- Timed action-bar blacklist and unblacklist notices; offline unblacklist notices are queued for next join.
- Per-player statistics with wood-type breakdowns via `/tcadmin check <player>`.
- Optional WorldGuard region checks with a custom `treecutter` flag and bypass permission.
- Optional PlaceholderAPI placeholder `%timber_status%`.
- Startup update check against the Modrinth API, including servers that report build metadata such as `26.3.build.30`.
- Runtime scheduling adapters for Bukkit-style servers and Folia.

---

## Requirements and dependencies

### Runtime

- Java 21 or newer on the server. The jar is compiled with `--release 21`.
- A Bukkit-compatible server. Build metadata targets Paper API `1.21.1`, declares `api-version: 1.21`, and marks the plugin Folia-supported.
- Supported Minecraft versions: `1.21.x` through `26.x`. Minecraft `1.20` and older are not supported.
- No LuckPerms API dependency; LuckPerms is detected by name at runtime and changes permission defaults.

### Build

- JDK 21.
- Gradle 9.2.0. The wrapper is pinned to `gradle-9.2.0-bin.zip`.

### Dependencies

| Dependency | Version | Scope | Purpose |
|---|---:|---|---|
| `io.papermc.paper:paper-api` | `1.21.1-R0.1-SNAPSHOT` | compile-only | Bukkit/Paper API |
| `com.sk89q.worldguard:worldguard-bukkit` | `7.0.9` | compile-only, soft depend | Region protection checks |
| `me.clip:placeholderapi` | `2.11.6` | compile-only, soft depend | `%timber_status%` placeholder |
| `org.jetbrains:annotations` | `24.1.0` | compile-only | Annotation support |

LuckPerms is a soft depend with no compiled API coordinate.

### Environment variables

No plugin-specific environment variables are read by the source. Build JVM options are in [`gradle.properties`](gradle.properties); wrapper distribution settings are in [`gradle/wrapper/gradle-wrapper.properties`](gradle/wrapper/gradle-wrapper.properties).

---

## Installation

1. Download the plugin jar from [Modrinth](https://modrinth.com/plugin/tree-cutter+/versions), or build it from source below.
2. Stop the server.
3. Copy `TreeCutter-<version>.jar` into the server's `plugins/` directory.

   ```bash
   # macOS/Linux
   cp /path/to/TreeCutter-<version>.jar <server-dir>/plugins/
   ```

   ```powershell
   # Windows PowerShell
   Copy-Item .\TreeCutter-<version>.jar "<server-dir>\plugins\"
   ```

4. Start the server. Default `config.yml`, `messages.yml`, and `stats.yml` files are created in the plugin data folder.
5. Edit the generated files as needed. Use `/tcadmin reload` for config and message changes; restart after changing installed hook plugins.

The plugin data folder uses the metadata name `Tree_Cutter`.

---

## Build from source

```bash
git clone https://github.com/Fluxoah/TreeCutter.git
cd TreeCutter
```

With Gradle 9.2.0 installed:

```bash
gradle buildAll
```

If `gradle/wrapper/gradle-wrapper.jar` is present, the wrapper can be used instead:

```bash
./gradlew build        # macOS/Linux
.\gradlew.bat build    # Windows
```

The wrapper JAR is ignored by [`.gitignore`](.gitignore), so a clean checkout may need the JAR restored or Gradle 9.2.0 installed directly.

Output:

```text
build/libs/TreeCutter-<version>.jar
```

`pruneLibs` removes other entries from `build/libs` and deletes legacy `build/subprojects` output before `jar` runs. No shaded dependency JARs, per-version JARs, sources JARs, or Javadoc JARs are produced.

---

## Usage

1. Grant `treecutter.use` and ensure the server is enabled (`enabled: true` or `/tcadmin server on`).
2. Hold a configured log material. An axe is required only when `behavior.require-axe: true`.
3. Sneak and break a log. With the default `behavior.sneak-required: true`, breaking while standing does not trigger a cut.
4. If the tool is likely to break, the first break is cancelled. Crouch and break a log from the same scanned tree again within `behavior.confirmation-time-seconds` to confirm.
5. Wait out `behavior.cooldown-seconds` before the next cut.

Leaves are removed after all scanned logs break. If durability limits the cut to fewer logs than the full tree, leaves are skipped. A leaf is kept only when a surviving log from another tree is closer to it than the felled tree's own logs were, so two touching canopies do not block each other's leaf removal. Vines, ladders, signs, torches, and other blocks attached to the felled logs or leaves break with the tree.

Example workflow:

```text
/tc on
/tc status
/tc off
/tcadmin server on
/tcadmin check <player>
/tcadmin reload
/tcmsg off
```

---

## Commands

`/tc` has aliases `/treecutter` and `/tree`. All `/tc` subcommands require the base node `treecutter.command.tc`; all `/tcadmin` subcommands require `treecutter.command.tcadmin`. `/tc` and `/tcmsg` are player-only. `/tcadmin` works from the console.

### Player commands

| Command | Additional permission | Description |
|---|---|---|
| `/tc` | `treecutter.command.tc.status` | Shows status; same as `/tc status` |
| `/tc on` | `treecutter.command.tc.on` | Enables TreeCutter for the player |
| `/tc off` | `treecutter.command.tc.off` | Disables TreeCutter for the player |
| `/tc status` | `treecutter.command.tc.status` | Shows player status; also requires `treecutter.use` |
| `/tc help` | `treecutter.command.tc.help` | Shows player help |
| `/tcmsg` | `treecutter.command.tcmsg` | Toggles blacklist warnings for blacklisted players |
| `/tcmsg stop` / `/tcmsg off` | `treecutter.command.tcmsg` | Same toggle as `/tcmsg` |

### Admin commands

| Command | Additional permission | Description |
|---|---|---|
| `/tcadmin` / `/tcadmin help` | `treecutter.command.tcadmin.help` | Shows admin help |
| `/tcadmin on` | `treecutter.command.tcadmin.on` | Enables the plugin globally |
| `/tcadmin off` | `treecutter.command.tcadmin.off` | Disables the plugin globally |
| `/tcadmin server [on\|off]` | `treecutter.command.tcadmin.server` | Shows or changes global state |
| `/tcadmin status [player]` | `treecutter.command.tcadmin.status` | Shows a player's enabled/blacklisted state |
| `/tcadmin reload` | `treecutter.command.tcadmin.reload` | Reloads config, messages, and permission defaults |
| `/tcadmin check <player>` | `treecutter.command.tcadmin.check` | Shows stored tree-cut statistics |
| `/tcadmin blacklist add <player>` | `treecutter.command.tcadmin.blacklist` | Adds a player to the blacklist |
| `/tcadmin blacklist remove <player>` | `treecutter.command.tcadmin.blacklist` | Removes a player from the blacklist |
| `/tcadmin blacklist list` | `treecutter.command.tcadmin.blacklist` | Lists blacklisted players |

Subcommand names are case-insensitive. Extra arguments beyond the documented syntax are ignored. Player-name completion includes online players and cached offline player names.

---

## Permissions

| Permission | Grants |
|---|---|
| `treecutter.use` | Tree felling itself |
| `treecutter.command.tc` | Base access to `/tc` |
| `treecutter.command.tc.on` | `/tc on` |
| `treecutter.command.tc.off` | `/tc off` |
| `treecutter.command.tc.status` | `/tc status` |
| `treecutter.command.tc.help` | `/tc help` |
| `treecutter.command.tc.*` | Every `/tc` base and subcommand node; does not include `/tcmsg` |
| `treecutter.command.tcmsg` | `/tcmsg` |
| `treecutter.command.tcadmin` | Base access to `/tcadmin` |
| `treecutter.command.tcadmin.on` | `/tcadmin on` |
| `treecutter.command.tcadmin.off` | `/tcadmin off` |
| `treecutter.command.tcadmin.server` | `/tcadmin server` |
| `treecutter.command.tcadmin.status` | `/tcadmin status` |
| `treecutter.command.tcadmin.reload` | `/tcadmin reload` |
| `treecutter.command.tcadmin.check` | `/tcadmin check` |
| `treecutter.command.tcadmin.blacklist` | All `/tcadmin blacklist` actions |
| `treecutter.command.tcadmin.help` | `/tcadmin help` |
| `treecutter.command.tcadmin.*` | Every `/tcadmin` base and subcommand node |
| `treecutter.bypass.worldguard` | Bypasses WorldGuard checks |

All permissions are declared with `default: false` in [`plugin.yml`](src/main/resources/plugin.yml). Runtime defaults change after startup:

- With LuckPerms present: all defaults remain `false`; grant nodes explicitly.
- Without LuckPerms: `treecutter.use`, `/tc`, `/tcmsg`, and `/tc` subcommands become `true` for everyone; `/tcadmin` nodes become OP-only. Wildcards and `treecutter.bypass.worldguard` remain `false`.

Command visibility hides `/tc` and `/tcadmin` without their base permission, and hides `/tcmsg` unless the player has its base permission and is blacklisted. Enforcement happens in the command executors, not only in the visibility listener.

---

## Configuration

Generated files live in the plugin data folder:

- `config.yml` — behavior, drops, hooks, notices, materials, update checker.
- `messages.yml` — chat, help, usage, stats, and placeholder text.
- `stats.yml` — persistent per-player statistics.

Edit `config.yml` and `messages.yml`, then run `/tcadmin reload`. State-changing commands write directly to `config.yml`.

### Default `config.yml`

<details>
<summary>Show default <code>config.yml</code> (click to expand/collapse)</summary>

```yaml
enabled: true

disabled-players: []
blacklist: []
blacklist-message-disabled: []
pending-unblacklist-notice: []
prefix: "&8[&3T&bC&8]"

behavior:
  sneak-required: true
  block-player-made-trees: true
  require-axe: false
  max-tree-size: 256
  cooldown-seconds: 1.0
  confirmation-required: true
  confirmation-time-seconds: 7
  cut-leaves: true

  tree-detection:
    max-leaf-search-radius: 3
    max-leaf-search-up: 5
    min-leaf-count: 4
    max-horizontal-spread: 6
    require-upward-growth: true

placed-log-tracking:
  player-placed: true
  command-placed: true
  max-fill-volume: 50000

notifications:
  blacklist-actionbar-seconds: 10
  unblacklist-actionbar-seconds: 7

drops:
  drop-items: true
  preserve-tool-durability: false
  allow-vanilla-drops: false
  creative-drops: true
  leaf-drop-enabled: true

hooks:
  worldguard:
    enabled: true
    deny-partial-breaks: true
  placeholderapi:
    enabled: true

update-checker:
  enabled: true

logs:
  - OAK_LOG
  - SPRUCE_LOG
  - BIRCH_LOG
  - JUNGLE_LOG
  - ACACIA_LOG
  - DARK_OAK_LOG
  - MANGROVE_LOG
  - CHERRY_LOG
  - PALE_OAK_LOG
  - CRIMSON_STEM
  - WARPED_STEM

leaves:
  - OAK_LEAVES
  - SPRUCE_LEAVES
  - BIRCH_LEAVES
  - JUNGLE_LEAVES
  - ACACIA_LEAVES
  - DARK_OAK_LEAVES
  - MANGROVE_LEAVES
  - CHERRY_LEAVES
  - PALE_OAK_LEAVES
  - AZALEA_LEAVES
  - FLOWERING_AZALEA_LEAVES
  - NETHER_WART_BLOCK
  - WARPED_WART_BLOCK
```

</details>

See [`src/main/resources/config.yml`](src/main/resources/config.yml) for the source file. Unknown material names in `logs` or `leaves` are skipped at load.

### Key options

| Key | Default | Effect |
|---|---:|---|
| `enabled` | `true` | Global master switch |
| `prefix` | `&8[&3T&bC&8]` | Prefix used when nonblank; `messages.yml` prefix is only a fallback |
| `behavior.sneak-required` | `true` | Require sneaking to trigger a cut |
| `behavior.block-player-made-trees` | `true` | Reject trees that fail leaf/upward-growth validation or contain tracked placed logs |
| `behavior.require-axe` | `false` | Require an axe in the main hand |
| `behavior.max-tree-size` | `256` | Maximum scanned logs |
| `behavior.cooldown-seconds` | `1.0` | Delay between successful cuts, in memory |
| `behavior.confirmation-required` | `true` | Require a second break when the tool may break |
| `behavior.confirmation-time-seconds` | `7` | Warning and confirmation window, in seconds |
| `behavior.cut-leaves` | `true` | Remove configured leaves after a full cut |
| `behavior.tree-detection.max-leaf-search-radius` | `3` | Horizontal leaf search radius around each log |
| `behavior.tree-detection.max-leaf-search-up` | `5` | How far above each log to search for leaves |
| `behavior.tree-detection.min-leaf-count` | `4` | Minimum leaves for natural-looking validation |
| `behavior.tree-detection.max-horizontal-spread` | `6` | Maximum X/Z spread from the broken log |
| `behavior.tree-detection.require-upward-growth` | `true` | Require upward trunk growth |
| `placed-log-tracking.player-placed` | `true` | Track hand-placed configured logs |
| `placed-log-tracking.command-placed` | `true` | Track parsed `setblock` / `fill` placements |
| `placed-log-tracking.max-fill-volume` | `50000` | Skip larger tracked `fill` volumes |
| `notifications.*` | `10` / `7` | Blacklist and unblacklist action-bar durations; clamped to at least one second |
| `drops.drop-items` | `true` | Drop one item per log when vanilla drops are disabled |
| `drops.preserve-tool-durability` | `false` | Never charge durability for logs |
| `drops.allow-vanilla-drops` | `false` | Use the server's natural block drop logic for logs |
| `drops.creative-drops` | `true` | Drop survival loot when felling in creative mode; `false` removes blocks with no drops |
| `drops.leaf-drop-enabled` | `true` | Use natural drops for removed leaves (hand-break loot, no durability) |
| `hooks.worldguard.enabled` | `true` | Enable WorldGuard checks when WorldGuard is installed |
| `hooks.worldguard.deny-partial-breaks` | `true` | Cancel the whole cut if any scanned block is protected |
| `hooks.placeholderapi.enabled` | `true` | Register the PlaceholderAPI expansion when available |
| `update-checker.enabled` | `true` | Check Modrinth for a compatible newer version at startup |

Placed-log tracking is in memory only and is not restored after a server restart. Command tracking recognizes `setblock` and `fill` from entity or command-block contexts; plain console commands are not tracked.

### Messages

[`messages.yml`](src/main/resources/messages.yml) contains player, admin, usage, stats, and placeholder messages. Supported replacements include `{prefix}`, `{player}`, `{time}`, `{tool}`, `{max}`, `{count}`, `{type}`, `{remaining}`, `{needed}`, `{date}`, and `{percent}`. Both `&` color codes and literal `§` codes are rendered.

The `blacklisted` message is normalized at runtime: legacy `/tvmsg off` is rewritten to `/tcmsg off`, and the hide-warning hint is appended if missing. To change the displayed prefix, set `config.yml` `prefix` to a nonblank value; leave it blank to use the `messages.yml` prefix.

---

## Hooks, stats, and placeholders

### WorldGuard

With WorldGuard installed and `hooks.worldguard.enabled: true`, TreeCutter registers a `treecutter` state flag with default `allow`. The hook checks build permission, `BLOCK_BREAK`, and the flag before felling.

```text
/rg flag <region> treecutter deny
/rg flag <region> treecutter allow
```

Players with `treecutter.bypass.worldguard` bypass these checks. With `deny-partial-breaks: true`, one protected block cancels the entire cut.

### PlaceholderAPI

When PlaceholderAPI is installed and the hook is enabled, the plugin registers:

```text
%timber_status%
```

It returns the configured `placeholder-enabled` or `placeholder-disabled` message based on the player's current TreeCutter state.

### Statistics

`stats.yml` records one tree cut, per-material log counts, and first/last cut times. Data is shown with `/tcadmin check <player>`, saved on disable, and auto-saved every five minutes. `/tcadmin reload` does not reload stats.

### Update checker

When `update-checker.enabled: true`, the plugin queries the Modrinth v2 API at startup with short timeouts, filters versions by server version and loader, and reports a newer version to the console and online OPs. The bug-report link is always logged. A pending notice is sent to OPs on later join. No files are downloaded automatically.

---

## Compatibility notes

The repository encodes the following support surface:

- Compiled against Paper API `1.21.1` with Java 21 bytecode.
- `plugin.yml` declares `api-version: 1.21` and `folia-supported: true`.
- The jar manifest advertises `Minecraft-Versions: 1.21.x - 26.x`.
- Scheduler adapters select Folia or Bukkit scheduling at runtime.
- Action bars use Paper or Spigot reflection where available and fall back to chat.

These are build metadata and implementation signals. Runtime evidence comes from the compatibility workflow described below.

---

## Compatibility testing

`.github/workflows/compatibility.yml` runs on pushes, pull requests, and manual dispatch. It uses the pinned builds in `.github/ci/server-builds.json`; the current pin is Minecraft `1.21.8` on Java `21`.

| Check | What it does |
|---|---|
| Plugin build | Builds `TreeCutter-<version>.jar` and verifies `plugin.yml` inside the archive. |
| Functional tests | Runs JUnit + MockBukkit tests for lifecycle, commands, permissions, configuration, listeners, stats, and tree breaking. |
| Bukkit API | Compiles every source against `spigot-api:1.21.1`, the Bukkit-compatible baseline. |
| Paper / Purpur / Folia | Downloads the pinned server jar, accepts the EULA, installs the plugin, starts the server, checks `/plugins` output and logs, then sends `stop`. |
| Spigot | Uses official BuildTools at a pinned build number to build the pinned Minecraft revision, then runs the same server checks. |

Each platform is an independent job. It records download/build, server startup, plugin load, and runtime log validation separately. Failures are reported separately, server logs are uploaded as artifacts, and the final `Compatibility report` job renders a result table from those artifacts in the GitHub Actions summary. The workflow does not merge pull requests.

Bukkit is an API, not a separate modern server distribution. The Bukkit API job reports API compatibility only; the Spigot server job supplies the available Bukkit-family runtime check. No standalone CraftBukkit runtime test is claimed.

To change the tested Minecraft version, add a pinned entry to `.github/ci/server-builds.json`, then run the workflow manually with that version. Unsupported versions fail during version resolution.

`.github/workflows/version-range.yml` discovers every published stable version from `1.21.x` through `26.x` from official sources, then runs the same server startup, plugin-load, and runtime checks for each platform/version combination with an available build. Spigot combinations use pinned official BuildTools builds. Combinations without an official build are not reported as passing.

---

## Versioning

TreeCutter versions use `MAJOR.MINOR.PATCH`, with optional `-prerelease` and `+build` suffixes.

- `MAJOR`: incompatible behavior, configuration, or API changes.
- `MINOR`: backward-compatible features.
- `PATCH`: backward-compatible fixes.

Current version: `3.1.2`. It is defined by `pluginVersion` in [`gradle.properties`](gradle.properties), validated by [`build.gradle`](build.gradle), and rendered into `plugin.yml` in the built jar. Override it for a one-off build with `gradle buildAll -PpluginVersion=3.1.2`.

---

## Releases

Release notes live in [`CHANGELOG.md`](CHANGELOG.md). Current release: `3.1.2`, a patch release that breaks vines, ladders, signs, torches, and other blocks attached to felled logs or leaves, and fixes update checking on server versions with build metadata.

---

## Project structure

```text
.
├── .github/
│   ├── ci/server-builds.json
│   ├── scripts/                 # server download, startup, validation, reporting
│   └── workflows/compatibility.yml
├── CHANGELOG.md
├── build.gradle
├── settings.gradle
├── gradle.properties
├── gradlew / gradlew.bat
├── gradle/wrapper/
│   └── gradle-wrapper.properties
├── src/test/                    # JUnit + MockBukkit tests
└── src/main/
    ├── java/org/Fluxoah/treeCutter/
    │   ├── TreeCutter.java
    │   ├── commands/       # /tc, /tcadmin, /tcmsg
    │   ├── hooks/          # WorldGuard integration
    │   ├── listeners/      # felling, placement tracking, notices, visibility
    │   ├── managers/       # config, messages, permissions, stats, notices
    │   ├── placeholders/   # PlaceholderAPI expansion
    │   └── utils/          # tree scan, updates, action bars, schedulers
    └── resources/
        ├── plugin.yml
        ├── config.yml
        └── messages.yml
```

---

## License

[Creative Commons Attribution-NonCommercial 4.0 International](LICENSE) © 2026 Fluxoah.

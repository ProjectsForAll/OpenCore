# Developer notes

## Layout

The build has four subprojects. `common` holds everything both editions share; `simple`
and `essentials` each hold an edition's main class and bundled resources (`plugin.yml`,
`config.yml`, `messages.yml`, the menus that differ), and essentials also holds its own
features. Each edition shades `common` into its jar. `libs` is the OpenDonut-Libs plugin.
All share the `gg.drak.opendonut` packages.

```text
gg.drak.opendonut
├─ OpenDonut             (common) abstract BOU BetterPlugin; creates the core services, then enables every Module in order
├─ OpenDonutSimple       (simple) the simple edition's main class; adds no modules
├─ OpenDonutEssentials   (essentials) adds the essentials modules after the shared ones
├─ config/               YamlFile (bundled defaults), CoreConfig (config.yml), Messages, ConfigFiles
├─ core/                 Module, PlayerLifecycle (per-player load/unload)
├─ database/             Database: BOU DBOperator pool, single ordered write thread, SQL dialect helpers
├─ command/              OdCommand: BOU SimplifiedCommand base with feature gating and helpers
├─ gui/                  Menu (BOU ScreenInstance with component titles), PagedMenu, Items
├─ teleport/             TeleportService: warmups and teleport guards
├─ util/                 Text (colours/MiniMessage), Numbers, Durations, ItemCodec, StoredLocation, ...
└─ <feature>/            one package per feature, each exposing a Module
```

Each feature is a `Module` (`enable`, `disable`, `reload`). Modules are always enabled; a
feature's switch is read when its commands and listeners run, which is what lets
`/serversettings` change features without a restart.

Commands extend `OdCommand` and must be declared in `plugin.yml`; BOU binds each by name
in the constructor, so each is constructed once per enable.

Shared code never refers to an essentials class. Essentials features plug into shared
ones from their module's `enable()` through registries: `PlayerValues.addResolver`
(placeholders), `ChatModule.addToken` (`chat.format` tokens), `StatsModule.addMenuValue` and
`addWipeListener` (`/stats`), `StaffModule.addWipePart` (`/wipe`), and
`LeaderboardsModule.addSource` (external boards such as `stars`). The 2.x import is
`LegacyMigration` in common, which `EssentialsMigration` extends with steps for its tables.
Essentials code reaches its own modules through `OpenDonutEssentials.get()`.

Nothing receives the plugin or another service through its constructor. Every class
resolves what it needs from `OpenDonut.getInstance()` and its Lombok getters
(`getConf()`, `getMessages()`, `getDatabase()`, `getEconomy()`, ...), usually in a field
initializer. Constructors take only real data (the player a menu is for, a command's
name). Because modules are built in order in `onBaseEnabled`, a module's field
initializer may only use services created before it; anything a module builds itself
(commands, menus, listeners) is created in `enable()`, after every module exists.

Accessors, setters and plain field-assigning constructors are Lombok (`@Getter`,
`@Setter`, `@RequiredArgsConstructor`/`@AllArgsConstructor`); static-only holders are
`@UtilityClass`. Console output goes through BOU's `logInfo`/`logWarning`/`logSevere`
on the plugin, never `getLogger()`.

Per-player data implements `PlayerLifecycle.PlayerData`: `load` runs on the database thread
during async pre-login (blocking database calls are fine there), `joined` runs on the main
thread after join, and `unload` queues saves on quit. Because loads and writes share the one database thread, a quick rejoin always
reads what the quit saved.

Soft dependencies (Vault, PlaceholderAPI, LuckPerms, WorldGuard, WorldEdit, packetevents, FancyHolograms)
are only touched from small `*Hook` classes (for FancyHolograms, `hologram.FancyTextHologram`;
for WorldEdit, `ffa.WorldEditSelections`)
that are loaded when the plugin is present. Holograms go through `hologram.TextHologram`, which
picks FancyHolograms or a plain text display.

## Jars

`build` produces `OpenDonut-Simple-<version>.jar` and `OpenDonut-Essentials-<version>.jar`
(the two editions; each shades only `common`) and `OpenDonut-<version>-libs.jar`, the
optional OpenDonut-Libs companion that ships vendored helpers (FastBoard, plus
FoliaLib/SignGUI/ConfigUpdater when `fromjar/OpenDonut-Libs.jar` is present). Neither
edition depends on it.

## Building

```powershell
.\gradlew.bat build                                           # Paper 26.2 API, tests, deploy/
.\gradlew.bat compileJava '-PpaperApi=26.3.build.135-beta'    # check against 26.3
```

Java 25 toolchain. Unit tests live in each subproject's `src/test/java`;
`BundledYamlTest` (in common) parses the bundled YAML of every subproject.

## Public API

```java
OpenDonutAPI api = OpenDonutAPI.get();   // null while OpenDonut is disabled
ITeam team = api.getTeamManager().getTeamByPlayer(uuid);
```

`ITeamManager`: `getTeam(name)`, `getTeamByPlayer(uuid)`, `isInTeam(uuid)`, `getAllTeams()`,
`getTeamCount()`. `ITeam`: name, display name, leader, members, PvP, team home, and role checks.
Add `softdepend: [OpenDonut]` to your `plugin.yml`.

## Placeholders

`%opendonut_<value>%` works in OpenDonut's own text (scoreboard, chat format, join messages)
with or without PlaceholderAPI, and through PlaceholderAPI everywhere else:

`money`, `money_raw`, `shards`, `shards_raw`, `credits`, `credits_raw`, `kills`, `deaths`,
`mob_kills`, `playtime`, `playtime_raw` (seconds), `team`, `ping`, `region`, `server_name`, `server_name_display`,
`server_discord_link`, `user_displayname`, `user_nickname`, `tag`,
`tag_left`, `tag_right`, `afk`, `combat`, `combat_seconds`, `homes`, `homes_max`,
`blocks_broken`, `blocks_placed`, `ffa_kills`.

## Database tables

All prefixed (`od_` by default): `balances`, `shards`, `credits`, `credit_shop_*`, `tags`,
`tag_*`, `player_settings`, `homes`, `teams`, `team_members`, `player_locations`,
`back_history`, `nicknames`, `player_stats`, `staff_state`, `staff_pending`, `inventories`,
`enderchests`, `inventory_backups`, `bans`, `reports`, `streamers`, `server_settings`,
`ffa_spawns`, `ffa_regions`, `ffa_region_settings`, `ffa_players`, `ffa_options`.

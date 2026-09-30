# Developer notes

## Layout

```text
gg.drak.opendonut
├─ OpenDonut             BOU BetterPlugin; creates the core services, then enables every Module in order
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

Soft dependencies (Vault, PlaceholderAPI, LuckPerms, WorldGuard, packetevents, FancyHolograms)
are only touched from small `*Hook` classes (for FancyHolograms, `hologram.FancyTextHologram`)
that are loaded when the plugin is present. Holograms go through `hologram.TextHologram`, which
picks FancyHolograms or a plain text display.

## Two jars

`build` produces `OpenDonut-<version>.jar` (the plugin; shades nothing) and
`OpenDonut-<version>-libs.jar`, the optional OpenDonut-Libs companion that ships vendored
helpers (FastBoard, plus FoliaLib/SignGUI/ConfigUpdater when `fromjar/OpenDonut-Libs.jar`
is present). OpenDonut itself does not depend on it.

## Building

```powershell
.\gradlew.bat build                                           # Paper 26.2 API, tests, deploy/
.\gradlew.bat compileJava '-PpaperApi=26.3.build.135-beta'    # check against 26.3
```

Java 25 toolchain. Unit tests live in `src/test/java`.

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
`mob_kills`, `playtime`, `team`, `ping`, `region`, `user_displayname`, `user_nickname`, `tag`,
`tag_left`, `tag_right`, `afk`, `combat`, `combat_seconds`, `homes`, `homes_max`,
`blocks_broken`, `blocks_placed`.

## Database tables

All prefixed (`od_` by default): `balances`, `shards`, `credits`, `credit_shop_*`, `tags`,
`tag_*`, `player_settings`, `homes`, `teams`, `team_members`, `player_locations`,
`back_history`, `nicknames`, `player_stats`, `staff_state`, `staff_pending`, `inventories`,
`enderchests`, `inventory_backups`, `bans`, `reports`, `streamers`.

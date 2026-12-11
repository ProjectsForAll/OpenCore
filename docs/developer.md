# Developer notes

## Layout

The build has four subprojects. `common` holds everything both editions share; `simple`
and `essentials` each hold an edition's main class and bundled resources (`plugin.yml`,
`config.yml`, `messages.yml`, the menus that differ), and essentials also holds its own
features. Each edition shades `common` into its jar. `libs` is the OpenCore-Libs plugin.
All share the `gg.drak.opencore` packages.

```text
gg.drak.opencore
├─ OpenCore             (common) abstract BOU BetterPlugin; creates the core services, then enables every Module in order
├─ OpenCoreSimple       (simple) the simple edition's main class; adds no modules
├─ OpenCoreEssentials   (essentials) adds the essentials modules after the shared ones
├─ config/               YamlFile (bundled defaults), CoreConfig (config.yml), Messages, ConfigFiles
├─ core/                 Module, PlayerLifecycle (per-player load/unload)
├─ database/             Database: BOU DBOperator pool, single ordered write thread, SQL dialect helpers
├─ command/              OcCommand: BOU SimplifiedCommand base with feature gating and helpers
├─ gui/                  Menu (BOU ScreenInstance with full-length titles), PagedMenu, Items
├─ teleport/             TeleportService: warmups and teleport guards
├─ util/                 Text (colours/MiniMessage, sending), Compat (server versions), Numbers, Durations, ItemCodec, ...
└─ <feature>/            one package per feature, each exposing a Module
```

Each feature is a `Module` (`enable`, `disable`, `reload`). Modules are always enabled; a
feature's switch is read when its commands and listeners run, which is what lets
`/serversettings` change features without a restart.

Switches live in each edition's bundled `features.yml` as a tree of `enabled` keys.
`getConf().feature("rtp.overworld")` is true only while `features.rtp.enabled` and
`features.rtp.overworld.enabled` are both on; a switch missing everywhere counts as on.
`FeaturesConfig.extract` turns an older `config.yml`'s flat `features.<name>-enabled` keys
into that tree on startup; add a mapping to its `FLAT_NAMES` when a flat key's feature is not
just its name without `-enabled`.

Commands extend `OcCommand` and must be declared in `plugin.yml`; BOU binds each by name
in the constructor, so each is constructed once per enable.

Shared code never refers to an essentials class. Essentials features plug into shared
ones from their module's `enable()` through registries: `PlayerValues.addResolver`
(placeholders), `ChatModule.addToken` (`chat.format` tokens), `StatsModule.addMenuValue` and
`addWipeListener` (`/stats`), `StaffModule.addWipePart` (`/wipe`), and
`LeaderboardsModule.addSource` (external boards such as `stars`).
Essentials code reaches its own modules through `OpenCoreEssentials.get()`.

Nothing receives the plugin or another service through its constructor. Every class
resolves what it needs from `OpenCore.getInstance()` and its Lombok getters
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

Soft dependencies (Vault, PlaceholderAPI, LuckPerms, WorldGuard, WorldEdit, packetevents, FancyHolograms, Lands)
are only touched from small `*Hook` classes (for FancyHolograms, `hologram.FancyTextHologram`;
for WorldEdit, `ffa.WorldEditSelections`)
that are loaded when the plugin is present. Holograms go through `hologram.TextHologram`, which
picks FancyHolograms or a plain text display.

OpenDungeons is not published to a repository either, so `integration.OpenDungeonsHook` reads it
by reflection (`getRuns().runOf(uuid)`, the run's `getKit()`, `getRuns().spectatedBy(uuid)`,
`getDungeonWorld().contains(world)`), under the plugin name `OpenDungeons` or its old name
`DungeonQuest`. Features ask `Integrations.inDungeon(player)` (in or spectating a run, inside the dungeons world),
`inDungeonKit(player)` (in a run that set their inventory to a kit) or `inDungeonWorld(location)`;
a new survival feature that touches flight, damage, respawns, teleports or inventories should check them.

MythicMobs is read the same way: `integration.MythicMobsHook` calls
`MythicBukkit.inst().getMobManager().getActiveMob(uuid)` and the active mob's `getMobType()`.
`Integrations.mythicMobType(entity)` returns the internal name, or null for a vanilla mob.

`staff.GodCommandClaim` points the bare `god` label at OpenCore's command one tick after startup
and removes other plugins' `ungod` (WorldGuard registers both before OpenCore enables).

## Jars

`build` produces `OpenCore-Simple-<version>.jar` and `OpenCore-Essentials-<version>.jar`
(the two editions; each shades only `common`) and `OpenCore-<version>-libs.jar`, the
optional OpenCore-Libs companion that ships vendored helpers (FastBoard, plus
FoliaLib/SignGUI/ConfigUpdater when `fromjar/OpenCore-Libs.jar` is present). Neither
edition depends on it.

## Building

```powershell
.\gradlew.bat build                                                              # Spigot 1.20.1 API, tests, deploy/
.\gradlew.bat compileJava compileTestJava '-PpaperApi=26.2.build.129-stable'     # check against Paper 26.2
.\gradlew.bat compileJava compileTestJava '-PpaperApi=26.3.build.135-beta'       # check against Paper 26.3
```

Java 25 toolchain, Java 17 output. Unit tests live in each subproject's `src/test/java`;
`BundledYamlTest` (in common) parses the bundled YAML of every subproject. A `-PpaperApi`
compile writes the same class folders as a normal build, so run `build` again afterwards
before deploying.

## Server versions

One set of jars runs on Spigot 1.20.1 (and the Forge hybrids built on it) through current
Paper. The rules that keep it that way:

- **Compile against the oldest API.** The code compiles against `spigot-api` 1.20.1, so
  anything newer or Paper-only fails to compile unless it goes through `util.Compat`, which
  looks it up by reflection and falls back to a 1.20.1 equivalent. Paper-only events are
  registered with `Compat.registerOptional`.
- **Adventure is shaded.** Spigot has no Adventure, so `adventure-api`, MiniMessage and
  `adventure-platform-bukkit` are shaded into each edition, relocated to
  `gg.drak.opencore.shaded.kyori`. Messages, action bars and titles go through
  `Text.send`/`Text.actionBar`/`Text.title`; item names, lore, inventory titles, scoreboard
  text and kick screens take legacy strings from `Text.legacy`/`Text.itemLegacy`. Never pass
  a `net.kyori` type to a Bukkit, Paper or BOU method: after relocation it is a different class.
- **Types that changed kind.** `InventoryView` (class → interface in 1.21) and `Biome`,
  `Sound`, `Attribute` (enum → interface) cannot be called directly in a way that links on
  both sides: use `Compat.topInventory` or `InventoryEvent#getInventory`, and call `getKey`
  through `Keyed`. Look up materials, entity types, enchantments and attributes that were
  added or renamed after 1.20.1 by vanilla id (`Compat.material`, `Compat.enchantment`,
  `Compat.maxHealth`, `SlayerCatalog`'s id lists), never by constant.
- **Item storage.** `ItemCodec` writes Paper's versioned item bytes on Paper and Bukkit object
  streams elsewhere; it reads both, but Paper-written data needs Paper to read.

What runs reduced before 1.20.5 / on Spigot: no hidden score numbers on the sidebar (needs
Paper 1.20.3+), glints and hidden tooltips use enchantment/flag stand-ins, the anvil, loom,
grindstone, stonecutter, smithing and cartography `/workbench` stations need Paper or 1.21+,
bed/anchor explosion rules need 1.20.4+, FFA experience pickup denial still eats the orb
outside Paper, and slayer's spawner-mob check only knows mobs spawned while OpenCore ran.

## Public API

```java
OpenCoreAPI api = OpenCoreAPI.get();   // null while OpenCore is disabled
ITeam team = api.getTeamManager().getTeamByPlayer(uuid);
```

`ITeamManager`: `getTeam(name)`, `getTeamByPlayer(uuid)`, `isInTeam(uuid)`, `getAllTeams()`,
`getTeamCount()`. `ITeam`: name, display name, leader, members, PvP, team home, and role checks.
Add `softdepend: [OpenCore]` to your `plugin.yml`.

## Permission checks

Check permissions through `gg.drak.opencore.util.PermissionHelper`, not `hasPermission`:
`PermissionHelper.has(sender, "opencore.commands.homes.others")` also accepts the node's former
names: its earlier `opencore.` name (`opencore.homes.others`) and the `donut*` / `opendonut.*`
names (see [Permissions](commands.md#permissions)). `isSet` does the same for
`isPermissionSet`. `modern(node)` gives a node's current name and `legacy(node)` its former
names. At enable, `applyToCommands` makes each command's `plugin.yml` permission accept the
former names too.

Name new nodes as `agent-docs/permission-docs.md` lays out: `opencore.<feature>.<sub-feature>`
for features, `opencore.commands.<command>.<sub-feature>` for commands (`default` for plain
use). When a node is renamed, add the new name and the old one to `RENAMED` (or
`RENAMED_PREFIXES` for runtime-built nodes) in `PermissionHelper`, so grants of the old name
keep working.

## Placeholders

`%opencore_<value>%` works in OpenCore's own text (scoreboard, chat format, join messages)
with or without PlaceholderAPI, and through PlaceholderAPI everywhere else. The former
`%opendonut_<value>%` form resolves to the same values; config files are rewritten to the new
prefix at startup.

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

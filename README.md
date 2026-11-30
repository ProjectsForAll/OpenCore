# OpenCore

DonutSMP-style survival core for **Spigot 1.20.1 through Paper 26.3** (v3, the recode), built on
[BukkitOfUtils](https://modrinth.com/plugin/bukkitofutils) (BOU).

Money, shards and credits, chat tags, homes, TPA, spawn, warps, `/back`, RTP and RTP
zones, teams, chat and display names, private messages, combat tag, AFK, the scoreboard,
stats, leaderboards, profiles, staff tools with offline-player support, bans, reports,
inventory backups, 54-slot ender chests, aliases, and more.

## Documentation

- [Commands & permissions](docs/commands.md)
- [Features](docs/features.md)
- [Configuration files](docs/configuration.md)
- [Developer notes](docs/developer.md) (architecture, API, placeholders, building)

## Install

1. Spigot or Paper **1.20.1** or newer (up to Paper **26.3**), on Java 17 or newer. Forge
   hybrids built on 1.20.1 Spigot (Mohist, Arclight, Youer) should load it too. Some features need
   a newer server and switch themselves off on older ones (see
   [Developer notes](docs/developer.md#server-versions)).
2. Put **BukkitOfUtils** (1.19.4+) and **one** OpenCore edition in `plugins/`:
   - `OpenCore-Simple` — the survival core listed above, including buy orders (`/order`).
   - `OpenCore-Essentials` — the same core plus the systems recoded from 2.x: progression
     and stars, collections, karma, bounties, pacifism (`/togglepvp`), wither/explosion
     toggles and community goals — plus slayer (`/slayer`, kills per mob with leaderboards).

   Both editions are the plugin `OpenCore` with the same data folder and tables, so a
   server can switch between them. `OpenCore-Libs` is optional; neither edition needs it.
3. Optional: Vault, PlaceholderAPI, LuckPerms, WorldGuard (double jump regions),
   packetevents (anti health indicator), DungeonQuest (keeps survival features out of dungeons),
   MythicMobs (slayer tracks for MythicMobs mobs; essentials).
4. Start once, then edit `plugins/OpenCore/config.yml` and restart (most settings reload
   with `/opencore reload`).

Storage is SQLite out of the box (`plugins/OpenCore/storage/opendonut.db`); set
`database.type: mysql` for a MySQL/MariaDB server. Tables use the `od_` prefix, so the
recode never touches tables an older OpenDonut left behind.

## Build

```powershell
.\gradlew.bat build
```

Needs a Java 25 JDK installed (Gradle's toolchain support finds it); the jars target Java 17.
Builds `OpenCore-Simple`, `OpenCore-Essentials` and `OpenCore-Libs` into each subproject's
`build/libs/` and copies them to `deploy/`. The code compiles against the Spigot 1.20.1 API;
check it against current Paper as well with
`.\gradlew.bat compileJava compileTestJava '-PpaperApi=26.2.build.129-stable'`.

| Subproject    | What it is                                                              |
|---------------|-------------------------------------------------------------------------|
| `common`      | Code and resources both editions share; shaded into each edition's jar  |
| `simple`      | The simple edition: its main class and bundled config/menus/messages    |
| `essentials`  | The essentials edition: the 2.x systems, their resources and 2.x import |
| `libs`        | The optional OpenCore-Libs companion plugin                            |

## License

See repository license / upstream notices as applicable.

# OpenDonut

DonutSMP-style survival core for **Paper 26.2 and 26.3** (v3, the recode), built on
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

1. Paper **26.2** or **26.3**, running on **Java 25**.
2. Put **BukkitOfUtils** (1.19.4+) and **one** OpenDonut edition in `plugins/`:
   - `OpenDonut-Simple` — the survival core listed above.
   - `OpenDonut-Essentials` — the same core plus the systems recoded from 2.x: progression
     and stars, collections, karma, bounties, pacifism (`/togglepvp`), wither/explosion
     toggles, community goals, buy orders (`/order`), and shards earned by being AFK — plus
     slayer (`/slayer`, kills per mob with leaderboards).

   Both editions are the plugin `OpenDonut` with the same data folder and tables, so a
   server can switch between them. `OpenDonut-Libs` is optional; neither edition needs it.
3. Optional: Vault, PlaceholderAPI, LuckPerms, WorldGuard (double jump regions),
   packetevents (anti health indicator).
4. Start once, then edit `plugins/OpenDonut/config.yml` and restart (most settings reload
   with `/opendonut reload`).

Storage is SQLite out of the box (`plugins/OpenDonut/storage/opendonut.db`); set
`database.type: mysql` for a MySQL/MariaDB server. Tables use the `od_` prefix, so the
recode never touches tables an older OpenDonut left behind.

## Build

```powershell
.\gradlew.bat build
```

Needs a Java 25 JDK installed (Gradle's toolchain support finds it). Builds
`OpenDonut-Simple`, `OpenDonut-Essentials` and `OpenDonut-Libs` into each subproject's
`build/libs/` and copies them to `deploy/`. Compile against Paper 26.3 with
`.\gradlew.bat compileJava '-PpaperApi=26.3.build.135-beta'`.

| Subproject    | What it is                                                              |
|---------------|-------------------------------------------------------------------------|
| `common`      | Code and resources both editions share; shaded into each edition's jar  |
| `simple`      | The simple edition: its main class and bundled config/menus/messages    |
| `essentials`  | The essentials edition: the 2.x systems, their resources and 2.x import |
| `libs`        | The optional OpenDonut-Libs companion plugin                            |

## License

See repository license / upstream notices as applicable.

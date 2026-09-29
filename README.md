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
2. Put **BukkitOfUtils** (1.19.2+) and **OpenDonut** in `plugins/`.
   `OpenDonut-Libs` is optional; OpenDonut itself does not need it.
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

Needs a Java 25 JDK installed (Gradle's toolchain support finds it). Jars land in `build/libs/`
and are copied to `deploy/`. Compile against Paper 26.3 with
`.\gradlew.bat compileJava '-PpaperApi=26.3.build.135-beta'`.

## License

See repository license / upstream notices as applicable.

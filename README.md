<div align="center">

<img src="docs/assets/banner.svg" alt="OpenCore" width="100%">

<br>

[![Minecraft](https://img.shields.io/badge/minecraft-1.20.1_–_26.3-298046?style=for-the-badge&colorA=191920)](https://www.minecraft.net)
[![Java](https://img.shields.io/badge/java-17+-ff6a3d?style=for-the-badge&colorA=191920)](https://adoptium.net)
[![Version](https://img.shields.io/badge/version-3.0.0-2bb3d9?style=for-the-badge&colorA=191920)](UPDATES.md)
[![BukkitOfUtils](https://img.shields.io/badge/requires-BukkitOfUtils-5ee2a0?style=for-the-badge&colorA=191920)](https://modrinth.com/plugin/bukkitofutils)
[![Discord](https://img.shields.io/badge/discord-join-5865f2?style=for-the-badge&colorA=191920&logo=discord&logoColor=white)](https://dsc.gg/streamline)
[![Issues](https://img.shields.io/github/issues/ProjectsForAll/OpenCore?style=for-the-badge&colorA=191920&colorB=ffb347)](https://github.com/ProjectsForAll/OpenCore/issues)

**OpenCore** is a DonutSMP-style survival core for Spigot 1.20.1 through Paper 26.3.<br>
One plugin for the economy, teleports, teams, chat, staff tools and more.

[Commands](docs/commands.md) · [Features](docs/features.md) · [Configuration](docs/configuration.md) · [Developer notes](docs/developer.md) · [Changelog](UPDATES.md) · [Issues](https://github.com/ProjectsForAll/OpenCore/issues)

</div>

> [!IMPORTANT]
> OpenCore needs **[BukkitOfUtils](https://modrinth.com/plugin/bukkitofutils)** 1.19.4 or newer.
> The server will not load OpenCore without it.

> [!WARNING]
> Back up your `plugins/` folder and database before upgrading from OpenDonut or OpenCore 2.x.

## 🚀 Features

- **Currencies.** Money, shards and credits, with `/pay`, `/baltop`, a credits shop and gifting.
- **Teleports.** Homes, TPA, spawns, warps, `/back`, RTP and RTP zones.
- **Social.** Teams, chat tags, nicknames and display names, private messages.
- **Status.** Scoreboard, stats, leaderboards, profiles, AFK and combat tag.
- **Player utilities.** 54-slot ender chests, `/workbench` stations, `/nv`, aliases and YAML menus.
- **Buy orders.** Players post `/order`s and others fill them.
- **Staff tools.** Bans, reports, inventory backups, `/fly` and more, with offline-player support.
- **Feature toggles.** Turn whole systems on or off in-game with `/serversettings`.
- **Placeholders.** `%opencore_<value>%` works with or without PlaceholderAPI.
- **SQLite or MySQL.** SQLite out of the box; MySQL/MariaDB with one setting.

See **[docs/features.md](docs/features.md)** for how each feature works and
**[docs/commands.md](docs/commands.md)** for every command and permission.

## 🖥️ Server admins

### Pick an edition

Put **one** OpenCore edition in `plugins/`, next to BukkitOfUtils:

| Edition | What it has |
|---|---|
| `OpenCore-Simple` | The survival core above, including buy orders (`/order`) |
| `OpenCore-Essentials` | The same core plus the systems recoded from 2.x: progression and stars, collections, karma, bounties, pacifism (`/togglepvp`), wither and explosion toggles, community goals, and slayer (`/slayer`) |

Both editions are the plugin `OpenCore` with the same data folder and tables, so a server can
switch between them. `OpenCore-Libs` is an optional companion; neither edition needs it.

### Install

1. Run Spigot or Paper **1.20.1** or newer (up to Paper **26.3**) on Java 17 or newer. Forge
   hybrids built on 1.20.1 Spigot (Mohist, Arclight, Youer) should load it too.
2. Put **BukkitOfUtils** and one OpenCore edition in `plugins/`.
3. Start the server once, then edit `plugins/OpenCore/config.yml`.
4. Restart, or run `/opencore reload` for most settings.

Some features need a newer server and switch themselves off on older ones; see
[Server versions](docs/developer.md#server-versions).

### 🔌 Optional plugins

| Plugin | What OpenCore uses it for |
|---|---|
| [Vault](https://www.spigotmc.org/resources/vault.34315/) | Lets other plugins use OpenCore money |
| [PlaceholderAPI](https://modrinth.com/plugin/placeholderapi) | `%opencore_<value>%` placeholders in other plugins |
| [LuckPerms](https://luckperms.net) | Editing a group's or player's OpenCore permissions in a menu |
| [WorldGuard](https://enginehub.org/worldguard) | Double jump regions |
| [packetevents](https://modrinth.com/plugin/packetevents) | Anti health indicator |
| OpenDungeons | Keeps survival features out of dungeon runs |
| [MythicMobs](https://mythiccraft.io) | Slayer tracks for MythicMobs mobs (Essentials) |

### 💾 Storage

Storage is SQLite out of the box (`plugins/OpenCore/storage/opendonut.db`). Set
`database.type: mysql` in `config.yml` for a MySQL or MariaDB server; see
[Database](docs/configuration.md#database). Tables use the `od_` prefix, so the recode never
touches tables an older OpenDonut left behind.

## 📦 Plugin developers

OpenCore has a small public API for teams:

```java
OpenCoreAPI api = OpenCoreAPI.get();   // null while OpenCore is disabled
ITeam team = api.getTeamManager().getTeamByPlayer(uuid);
```

Add OpenCore as a soft dependency in your `plugin.yml`:

```yaml
softdepend: [OpenCore]
```

OpenCore also `provides: [OpenDonut]`, so plugins that depend on its former name load as before.
See [Public API](docs/developer.md#public-api) and [Placeholders](docs/developer.md#placeholders)
for the full list.

## 🔨 Building from source

You need a **JDK 25** installed (Gradle's toolchain finds it); the jars target Java 17.

```powershell
.\gradlew.bat build
```

This builds `OpenCore-Simple`, `OpenCore-Essentials` and `OpenCore-Libs` into each subproject's
`build/libs/` and copies them to `deploy/`.

<details>
<summary>Check against current Paper</summary>

The code compiles against the Spigot 1.20.1 API. Check it against Paper as well:

```powershell
.\gradlew.bat compileJava compileTestJava '-PpaperApi=26.2.build.129-stable'
.\gradlew.bat compileJava compileTestJava '-PpaperApi=26.3.build.135-beta'
```

Run `build` again afterwards before deploying; a `-PpaperApi` compile writes the same class folders.

</details>

<details>
<summary>Project layout</summary>

| Subproject | What it is |
|---|---|
| `common` | Code and resources both editions share; shaded into each edition's jar |
| `simple` | The Simple edition: its main class and bundled config, menus and messages |
| `essentials` | The Essentials edition: the 2.x systems, their resources and the 2.x import |
| `libs` | The optional OpenCore-Libs companion plugin |

</details>

## 🤝 Contributing

Open pull requests against the `recode` branch of
[ProjectsForAll/OpenCore](https://github.com/ProjectsForAll/OpenCore). Read
[docs/developer.md](docs/developer.md) first: it covers the version-compatibility rules and how
permission nodes are named.

## 💬 Support

Report bugs on the [issue tracker](https://github.com/ProjectsForAll/OpenCore/issues), and ask
questions or chat on [Discord](https://dsc.gg/streamline).

## 📜 Credits

| Project | What OpenCore uses |
|---|---|
| [BukkitOfUtils](https://modrinth.com/plugin/bukkitofutils) | The plugin framework OpenCore is built on |
| [Adventure](https://github.com/KyoriPowered/adventure) | Text, MiniMessage and titles (shaded) |
| [FastBoard](https://github.com/MrMicky-FR/FastBoard) | Vendored in the optional OpenCore-Libs |

## ⚖️ License

This repository does not include a license file yet.

<div align="center">
<sub>One core. Every survival basic.</sub>
</div>

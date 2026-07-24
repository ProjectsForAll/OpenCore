# Dependencies

## Hard (required)

| Plugin | Why |
|--------|-----|
| **BukkitOfUtils** | BOU framework (`BetterPlugin`, `/boup menu`, Folia-safe utils) |
| **OpenDonut-Libs** | Spigot `libraries:` downloader for JDBC/Redis/Mongo + vendored Folia helpers; must load before OpenDonut |
| **packetevents** | Packet features (anti-health indicator, etc.) |

Declared in OpenDonut `plugin.yml` as `depend`.

## Soft (optional)

| Plugin | Integration |
|--------|-------------|
| Vault | Economy API |
| Essentials | Soft economy / command coexistence |
| PlaceholderAPI | Placeholders, scoreboard, chat |
| LuckPerms | Prefixes, ranks, permissions |
| FastAsyncWorldEdit | World edit tooling coexistence |
| WorldGuard | Double-jump flag, region tools, `/donutwg` |
| ProtocolLib | Soft protocol compat |
| ProtocolSupport | Soft protocol compat |
| ViaVersion / ViaBackwards / ViaRewind | Soft multi-version |
| Geyser-Spigot | Bedrock soft-compat |

## Gradle compile-only APIs

From `build.gradle` (not bundled unless noted):

- `paper-api` 1.21.x
- VaultAPI
- PlaceholderAPI
- WorldGuard Bukkit
- LuckPerms API
- packetevents-spigot
- BukkitOfUtils (`gg.drak:BukkitOfUtils:1.19.0`)

Runtime libraries for SQL/Redis/Mongo are declared in `plugin.yml` `libraries:` (Spigot library downloader) on **OpenDonut-Libs** and **OpenDonut** — they are not shaded into either jar.

# Dependencies

## Hard (required)

| Plugin | Why |
|--------|-----|
| **OpenDonut-Libs** | Shaded JDBC/Redis/Mongo/utilities; must load first |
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

Runtime libraries for SQL/Redis/Mongo are shaded into **OpenDonut-Libs**, not the main jar.

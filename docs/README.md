# OpenDonut Documentation

**OpenDonut** is a Paper 1.21 SMP core plugin (v2.2) that bundles economy, teleportation, teams/claims, crates, shops, PvP systems, progression, collections, staff tools, and more into one Folia-compatible package.

| | |
|---|---|
| **Main class** | `gg.drak.opendonut.DonutSMPCore` |
| **API version** | 1.21 |
| **Java** | 21 |
| **Folia** | Supported |
| **Author** | MS STUDIOS |

---

## Documentation map

### Getting started
- [Installation](getting-started/installation.md) — jars, dependencies, first boot
- [Quick start](getting-started/quick-start.md) — minimal setup checklist
- [Updating](getting-started/updating.md) — safe upgrade notes

### Configuration
- [Overview](configuration/overview.md) — file layout and reload points
- [config.yml reference](configuration/config-yml.md) — every major section
- [Feature toggles](configuration/feature-toggles.md) — `features.*` kill-switches
- [Database](configuration/database.md) — SQLite / MySQL / MongoDB
- [Redis & cross-server](configuration/cross-server.md) — multi-proxy sync
- [Messages & GUIs](configuration/messages-and-guis.md) — YAML customization
- [RTP config](configuration/rtp.md) — `donutrtpconfig.yml`

### Commands
- [Command index](commands/index.md)
- [Player commands](commands/player.md)
- [Staff commands](commands/staff.md)
- [Admin commands](commands/admin.md)

### Features
- [Economy & money](features/economy.md)
- [Shop, sell & worth](features/shop-sell-worth.md)
- [Auction house & orders](features/auction-orders.md)
- [Shards & Billford](features/shards-billford.md)
- [Credits](features/credits.md)
- [Homes, TPA, spawn & warps](features/teleportation.md)
- [RTP & RTP zones](features/rtp.md)
- [Teams](features/teams.md)
- [Claims, lands & map](features/claims.md)
- [Nations & wars](features/nations-wars.md)
- [Progression (stars)](features/progression.md)
- [Wither toggle](features/withertoggle.md)
- [Explosion toggle](features/explosiontoggle.md)
- [Collections](features/collections.md)
- [Karma](features/karma.md)
- [Crates & keyall](features/crates.md)
- [AFK zones](features/afk-zones.md)
- [Advent calendar](features/advent.md)
- [Duels, queue & bounty](features/duels-bounty.md)
- [Combat tag](features/combat.md)
- [Chat, tags & nicknames](features/chat-display.md)
- [Leaderboards & playtime](features/leaderboards-playtime.md)
- [Staff tools](features/staff-tools.md)
- [Punishments & reports](features/punishments-reports.md)
- [Player QoL](features/player-qol.md)
- [Scoreboard & anti-health](features/scoreboard.md)
- [Stream / go-live](features/streaming.md)
- [ClearLag & spawn stash](features/utility.md)
- [Inventory backup](features/inventory-backup.md)
- [Aliases](features/aliases.md)
- [Amethyst tools](features/amethyst-tools.md)
- [Media rank](features/media.md)

### Admin
- [Permissions](admin/permissions.md)
- [LuckPerms setup](admin/luckperms.md)
- [In-game editors](admin/editors.md)
- [Server settings GUI](admin/server-settings.md)
- [Troubleshooting](admin/troubleshooting.md)

### Developer
- [Building from source](developer/building.md)
- [Public API](developer/api.md)
- [Placeholders](developer/placeholders.md)
- [Architecture notes](developer/architecture.md)

### Reference
- [File index](reference/file-index.md)
- [Soft dependencies](reference/dependencies.md)
- [FAQ](reference/faq.md)

---

## Jars you need

| Jar | Role |
|-----|------|
| `OpenDonut-2.2-libs.jar` | Libraries plugin (loads at `STARTUP`) |
| `OpenDonut-2.2.jar` | Main plugin |
| **BukkitOfUtils** (external) | Hard dependency — BOU 1.19.0+ |
| **packetevents** (external) | Hard dependency — install separately |

Built artifacts are typically produced under `deploy/`.

---

## License / support

This documentation describes the OpenDonut plugin as configured in this repository. Feature availability depends on `features.*` toggles and installed soft dependencies (Vault, PlaceholderAPI, LuckPerms, WorldGuard, etc.).

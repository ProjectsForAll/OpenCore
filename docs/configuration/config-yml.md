# config.yml reference

Path: `plugins/OpenDonut/config.yml`

This page summarizes major sections. Inline comments in the file are authoritative for edge cases.

---

## Identity & networking

### `server-id`

Unique backend name (e.g. `survival-1`). Required for Redis / cross-server routing.

### `redis`

| Key | Default | Notes |
|-----|---------|-------|
| `enabled` | `false` | Master switch |
| `host` / `port` / `password` / `timeout` | localhost:6379 | Connection |

Used by combat sync, inventory transfer helpers, enderchest locks, keyall sync, border bridge transfers, etc.

### `cross-server`

| Key | Default | Notes |
|-----|---------|-------|
| `inventory-sync` | `false` | Restore inv/armor/XP/health/food across backends (needs shared MySQL) |

### `world-servers`

Maps world names → proxy server names for transfers:

```yaml
world-servers:
  world: "survival-1"
  spawn: "hub"
```

---

## Database

```yaml
database:
  type: sqlite   # sqlite | mysql | mongodb
  mysql: { host, port, database, username, password, useSSL }
  mongodb: { uri, database }
```

See [Database](database.md).

---

## Economy

```yaml
economy:
  enabled: false
  currency-name: "Dollar"
  currency-name-plural: "Dollars"
  starting-balance: 0.0
```

Enable only when OpenDonut should provide the Vault economy. See [Economy](../features/economy.md).

---

## Teleport / spawn

| Section | Role |
|---------|------|
| `tpa` | Request timeout; shared teleport warmup countdown |
| `spawns` | First-join spawn, respawn-to-spawn, cross-server respawn |
| `double-jump` | Lobby double-jump; optional WG flag `double-jump-allowed` |
| `first-join-rtp` | RTP new players once |
| `respawn-rtp` | RTP after death |
| `rtp-zone` | Stand-in-zone countdown RTP |
| `border-bridge` | Near-border proxy transfer |

---

## Scoreboard

```yaml
scoreboard:
  enabled: true
  title: "..."
  update-interval: 20
  lines: [...]
```

Supports PlaceholderAPI placeholders when PAPI is installed.

---

## Crates & keyall

- `donutcrates.<type>` — display, hologram, key item, messages, location
- Built-in types: `common`, `prime`, `crimson`, `amethyst`, `gold`
- Custom section keys map to runtime slots in file order; override with `runtime-type`
- `donutkeyall` — interval auto-key giveaways

---

## Punishments

`donutpunishments` — ban ID format, appeal text, Discord webhook options.

---

## Commands enable map

`commands:` toggles individual command groups (e.g. kill, nightvision, findplayer, warp, advent).

---

## Shards / worth / duels

| Section | Role |
|---------|------|
| `shards-everywhere` | Passive shard drip |
| `worth` | Lore price display options |
| `duels` | Arena regen, cross-server debug |

---

## `features`

Master kill-switches — see [Feature toggles](feature-toggles.md).

---

## Progression / collections / karma

| Section | Role |
|---------|------|
| `progression` | Star formula, chat stars, vanilla-stats mode |
| `collections` | Track break/kills/fish; vanilla-stats mode |
| `karma` | Amounts, windows, regex patterns for wb/welcome/gg |

---

## Misc systems

| Section | Role |
|---------|------|
| `cmi-homes` | Path to legacy CMI SQLite |
| `inventory-backup` | Snapshot triggers & world filters |
| `enderchest` | Title + Redis cross-server lock |
| `clearlag` | Interval, warning, messages |
| `chat.custom-format` | Chat layout + PAPI |
| `display-name` | `%opendonut_user_displayname%` format |
| `connection-messages` | Join/quit lines |
| `anti-health-indicator` | Fake health packets |
| `credits` | Credits currency toggle |
| `placeholderapi.auto-install-expansions` | eCloud auto-download list |
| `billford-npc` | Trader NPC skin/hologram |
| `afk-zones` | Countdown seconds |
| `leaderboard-hologram` | Location, refresh, view distance |
| `combat` | Tag duration, combat-log, allowed commands |
| `auction` | Expiration, listing limits |
| `claims` | Chunk costs, levels, upkeep, web-map |
| `mob-spawn-filter` | Player settings related radius |
| `advent` | Calendar title + day reward commands |
| `team-colors` | Member / enemy / no-team colors |
| `command-aliases` | Extra aliases for `/donutsmpcore` |

---

## Editing tips

1. Change one section at a time on production.
2. After schema-related edits, restart fully.
3. Prefer `/serversettings` for boolean `features.*` toggles during testing.

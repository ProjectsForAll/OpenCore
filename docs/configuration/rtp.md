# RTP configuration

Primary file: `plugins/OpenDonut/donutrtpconfig.yml`  
Related: `config.yml` → `first-join-rtp`, `respawn-rtp`, `rtp-zone`, `features.rtp-enabled`

## World sections

Each of `overworld`, `nether`, `end` supports:

| Key | Meaning |
|-----|---------|
| `world-name` | Bukkit world name |
| `use-world-border` | Clamp RTP to world border |
| `biomes` | Optional biome allow-list (`[]` = any) |
| `max-radius` / `min-radius` | Distance from center |
| `center-x` / `center-z` | RTP origin |
| `shape` | `square` or `circle` |
| `max-y` / `min-y` | Vertical bounds |

Example:

```yaml
overworld:
  world-name: "world"
  use-world-border: false
  max-radius: 10000
  min-radius: 500
  center-x: 0
  center-z: 0
  shape: "square"
  max-y: 320
  min-y: -64
```

## Cross-server regions GUI

```yaml
regions:
  enabled: false
  gui-size: 27
  gui-title: "RTP -> Select Region"
  servers:
    na:
      server-id: "survival-na"
      name: "#00FC88North America"
      material: GRASS_BLOCK
      slot: 11
      lore:
        - "#FFFFFFClick to RTP on NA"
```

Requires Redis. Each `server-id` must match that backend's `config.yml` `server-id`. See [Cross-server](cross-server.md).

## First-join & respawn RTP

Configured in `config.yml` (not `donutrtpconfig.yml`):

- `first-join-rtp` — once per player lifetime
- `respawn-rtp` — after death (respect bed/anchor; world blacklist; location pool)

Bypass respawn RTP with `donutsmpcore.respawnrtp.bypass` (default `false` even for OP).

## RTP zones

Admin tools: `/rtpzone` (`donutcore.admin`).  
Hologram/title settings: `config.yml` → `rtp-zone`.

Players stand in a selected region for `countdown-seconds`, then teleport to a random overworld location.

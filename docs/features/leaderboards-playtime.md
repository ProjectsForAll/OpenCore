# Leaderboards & playtime

## Leaderboards

Toggles:

```yaml
features:
  leaderboards-enabled: true
  leaderboard-ranks-enabled: true
```

| Command | Use |
|---------|-----|
| `/leaderboards` | Player GUI (money, deaths, playtime, mob kills, blocks broken/placed) |
| `/leaderboard spawn\|holotp\|remove\|refresh\|info` | Hologram admin |

Hologram settings:

```yaml
leaderboard-hologram:
  refresh-interval: 30
  view-distance: 48
```

LuckPerms group rewards for top players: `leaderboards.yml` (when ranks enabled).

Also see progression/collections dedicated boards:

- `/progressionleaderboard`
- `/collectionsleaderboard`

Progression (`/progboard`), collections (`/clb` / `/collectionsleaderboard`), playtime, and `/leaderboards` GUIs share one in-memory cache:

- Preload on server start (and again when collections finishes initializing)
- Full refresh every 3 minutes
- Opening any board shows a **non-empty** cache immediately when available, then reloads that board on a dedicated executor (so opens are never stuck behind the full refresh) and recaches the result
- Empty refresh results are not cached, so boards keep hitting the loader instead of staying blank

`/leaderboards` uses the modern async head GUI (not the legacy obfuscated cache). Money reads `donut_economy`; playtime/deaths/mob kills use vanilla statistics (with progression / `player_stats` fallbacks for block boards).

When `collections.use-vanilla-stats` is enabled, collection boards rank from live vanilla statistics (SQL counters are not written in that mode).

## Playtime

| Command | Permission |
|---------|------------|
| `/playtime [player]` | `donutsmpcore.playtime` (+ `.others`) |
| `/playtimetop` | `donutsmpcore.playtime` |

Stock scoreboard can show `%donutsmpcore_playtime%`.

## Stats GUI

Toggle: `features.stats-enabled`  
`/stats [player]` — GUI `guis/statsgui.yml`  
Others: `donutsmpcore.stats.others`

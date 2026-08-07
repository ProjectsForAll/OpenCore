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
| `/leaderboards` | Player GUI |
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

Progression (`/progboard`), collections (`/clb` / `/collectionsleaderboard`), and playtime leaderboard GUIs share one in-memory cache:

- Preload on server start (and again when collections finishes initializing)
- Full refresh every 3 minutes
- Opening any board shows the cache immediately when available, then reloads that board asynchronously and recaches the result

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

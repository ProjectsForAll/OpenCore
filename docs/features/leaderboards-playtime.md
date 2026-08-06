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

Progression, collections, and playtime leaderboard GUIs preload into an in-memory cache on server start (and refresh every 2 minutes) so opening boards does not wait on a cold database query.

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

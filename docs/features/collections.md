# Collections

Hypixel-style collection tracking with menus and leaderboards. **Menus + LBs only — no gameplay rewards.**

Toggle: `features.collections-enabled`

## Config

```yaml
collections:
  track-block-break: true
  track-mob-kills: true
  track-fishing: true
  use-vanilla-stats: false
```

## Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/collections [player]` | `donutsmpcore.collections` (+ `.others`) | Open menu |
| `/collectionsleaderboard` | — | Overall / category / specific LBs |
| `/collsyncstats [player]` | `donutsmpcore.collections.syncstats` | Sync from vanilla stats |

Aliases: `collection`, `col`, `clb`, `collectionslb`, etc.

## Tracked collections

Defaults cover farming, mining (incl. nether blocks, copper, amethyst, dirt), combat drops, foraging (logs, nether stems, leaves), fishing, plus water/lava bucket fills.

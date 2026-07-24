# Progression (stars)

Cosmetic star / skill leveling. **No combat buffs or loot bonuses.**

Toggle: `features.progression-enabled`

## Config

```yaml
progression:
  formula-multiplier: 250
  formula-base: 500
  max-needed: 5000
  chat-stars-enabled: true
  skill-xp-per-level: 1000
  use-vanilla-stats: false
```

When `use-vanilla-stats: true`, counters read through vanilla Minecraft statistics (not stored); stars still derive from weighted XP. `/progboard` ranks from those live vanilla stats for online and known players (it does not use the progression SQL counters in that mode).

## Commands

| Command | Description |
|---------|-------------|
| `/progression` (`/prog`) | GUI / stars / exp / skills |
| `/progressionleaderboard` | Star & exp-gain boards |
| `/progsyncstats [player]` | Sync vanilla stats → counters (`donutsmpcore.progression.syncstats`) |

Admin management: `donutsmpcore.progression.admin`

## Chat / placeholders

- `%opendonut_star_emoji%`
- `%opendonut_star_level%`
- `%opendonut_star_exp%`
- `%opendonut_star_exp_<type>%`

Exp types include: `broken_blocks`, `placed_blocks`, `kills`, `mob_kills`, `fish_caught`, `items_enchanted`, `chat_messages`, `items_crafted`, `joins`, `elytra_flight`, `walking`, `swimming`, `items_picked_up`, `items_dropped`.

| Stat | Weight | Unit |
|------|--------|------|
| Elytra flight | 1.0 | per block |
| Walking / running | 1.0 | per block |
| Swimming | 1.0 | per block (meter) |
| Items picked up | 0.5 | per item |
| Items dropped | 0.5 | per item |

Stock chat format can prefix messages with star emoji + level.

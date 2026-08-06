# Progression (stars)

Cosmetic star / skill leveling. **No combat buffs or loot bonuses.**

Toggle: `features.progression-enabled`

## Config

`config.yml`:

```yaml
progression:
  formula-multiplier: 250
  formula-base: 500
  max-needed: 5000
  chat-stars-enabled: true
  skill-xp-per-level: 1000
  use-vanilla-stats: false
```

`progression.yml` (XP weights per category — edit then `/donutsmpcore reload`):

```yaml
weights:
  broken_blocks: 1.0
  placed_blocks: 0.5
  kills: 5.0
  mob_kills: 2.0
  fish_caught: 10.0
  items_enchanted: 1.5
  chat_messages: 0.5
  items_crafted: 10.0
  joins: 0.5
  leaves: 0.5
  elytra_flight: 1.0
  walking: 1.0
  swimming: 1.0
  items_picked_up: 0.5
  items_dropped: 0.5
```

When `use-vanilla-stats: true`, most counters read through vanilla Minecraft statistics (not stored); stars still derive from weighted XP. `/progboard` ranks from those live vanilla stats for online and known players. **Chat messages**, **joins**, and **leaves** have no vanilla totals, so they are always tracked in OpenDonut storage (and appear on `/progression` / `/progboard`) even in vanilla mode.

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

Exp types include: `broken_blocks`, `placed_blocks`, `kills`, `mob_kills`, `fish_caught`, `items_enchanted`, `chat_messages`, `items_crafted`, `joins`, `leaves`, `elytra_flight`, `walking`, `swimming`, `items_picked_up`, `items_dropped`.

Default weights (overridable in `progression.yml`):

| Stat | Weight | Unit |
|------|--------|------|
| Broken blocks | 1.0 | per block |
| Placed blocks | 0.5 | per block |
| Player kills | 5.0 | per kill |
| Mob kills | 2.0 | per kill |
| Fish caught | 10.0 | per catch |
| Items enchanted | 1.5 | per enchant |
| Chat messages | 0.5 | per message |
| Items crafted | 10.0 | per craft |
| Joins | 0.5 | per join |
| Elytra flight | 1.0 | per block |
| Walking / running | 1.0 | per block |
| Swimming | 1.0 | per block (meter) |
| Items picked up | 0.5 | per item |
| Items dropped | 0.5 | per item |

`/progression` shows every category (including chat) plus skills. `/progboard` has a board for each category.

Stock chat format can prefix messages with star emoji + level.

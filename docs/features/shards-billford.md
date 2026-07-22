# Shards & Billford

## Shards

Secondary currency separate from Vault money.

Toggle: `features.shards-enabled`  
Direct shop: `features.shardshop-direct`

### Commands

| Command | Use |
|---------|-----|
| `/shards [player]` | View balance |
| `/shards give\|take\|set\|reset <player> [amount]` | Admin |
| `/shardshop` | Open shard shop |

### Passive drip

```yaml
shards-everywhere:
  # interval / amounts configured in config.yml
```

### Scoreboard

Default board uses `%donutsmpcore_shards%` (legacy placeholder id still used in stock scoreboard lines).

## Billford trader

NPC trader with hologram and trade GUI.

```yaml
billford-npc:
  enabled: true
  skin-username: "Victoh"
  view-distance: 48
  hologram: { ... }
```

### Commands

| Command | Permission |
|---------|------------|
| `/billford` | `donutbillford.admin` |
| `/spawnbillfordnpc` | `donutbillford.npc.admin` |
| `/removebillfordnpc` | `donutbillford.npc.admin` |

GUI: `guis/billfordgui.yml`

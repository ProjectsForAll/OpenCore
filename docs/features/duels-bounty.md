# Duels, queue & bounty

## Duels

Toggle: `features.duels-enabled`

```yaml
duels:
  arena-regen: true
  cross-server-debug: false
```

| Command | Description |
|---------|-------------|
| `/duel <player>` | Challenge to 1v1 |
| `/queue [leave]` | Casual duel queue |
| `/leave` | Leave current duel |

Arena regeneration can rebuild the fight area after matches.

## Bounty

Toggle: `features.bounty-enabled`

```
/bounty
/bounty add <player> <amount>
/bounty <player>
```

Places or views money bounties on players. Cross-server sync bridge exists when the network stack is configured.

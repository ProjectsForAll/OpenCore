# Amethyst tools & boosters

Timed special tools granted by admins.

## Config

`amethyst_tools.yml` — durations, names, lore, and behavior knobs for:

- Amethyst pickaxe
- Amethyst axe
- Sell axe
- Amethyst shovel
- Amethyst bucket
- Shard booster

## Grant command

```
/donutsmpcore give <player> amethyst-pickaxe [duration]
/dsc give <player> amethyst-axe [duration]
# …other tool ids as listed in-game / messages
```

Permission: `donutcore.admin`  
Aliases: `/dsc`, plus any under `command-aliases.donutsmpcore`.

## Related

Sell-axe interactions with sell multipliers are handled by dedicated listeners. Messages for expiry/use live in `messages.yml` under amethyst-tools related keys.

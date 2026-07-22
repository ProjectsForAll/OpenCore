# Crates & keyall

Toggle: `features.crates-enabled`

## Crate types

Configured under `donutcrates` in `config.yml`. Stock types:

- `common`
- `prime`
- `crimson`
- `amethyst`
- `gold`

Each type has display name, key item, GUI text, hologram lines, and messages. Reward pools live in `rewards/<type>craterewards.yml`.

Custom section keys are supported; they map to runtime slots in file order unless you set `runtime-type`.

## Commands

| Command | Use |
|---------|-----|
| `/crates` | Player crates GUI |
| `/cratekeys <give\|take\|set\|check> …` | Manage keys |
| `/crateadmin` (`/ca`) | Remove crates, reset keys, editor, types |
| `/crateeditor` | In-game reward editor |
| `/resetcratesall` | Reset locations & holograms |
| `/donutsmpcore setcrate …` | Placement helpers (admin) |

Permission for admin tools: `donutcore.admin`

## Keyall

```yaml
donutkeyall:
  # interval and key type amounts
```

Periodically gives keys to online players. May sync across network when Redis is enabled.

## Workflow

1. Edit rewards with `/crateeditor`
2. Place crates in the world (admin setcrate / crateadmin)
3. Give keys via `/cratekeys` or keyall / store commands
4. Players right-click crates to choose a reward

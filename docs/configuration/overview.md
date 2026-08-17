# Configuration overview

OpenDonut loads YAML from `plugins/OpenDonut/`. Defaults ship in the jar under `src/main/resources/`.

## File layout

| File / folder | Purpose |
|---------------|---------|
| `config.yml` | Master settings: DB, Redis, features, combat, claims, crates, chat, … |
| `messages.yml` | Localized / styled messages |
| `donutrtpconfig.yml` | RTP radii, worlds, optional region GUI |
| `itemprices.yml` | Worth / sell fallback prices (shop sell price wins when set) |
| `sellmultiplier.yml` | Sell multiplier tiers |
| `leaderboards.yml` | LuckPerms rank rewards for top players |
| `amethyst_tools.yml` | Timed special tools |
| `guis/**` | Inventory GUI layouts (shop, homes, AH, teams, …) |
| `rewards/*craterewards.yml` | Crate reward pools |

Translated companion files (`*_translated.yml`) may exist in the jar for localization pipelines; the live server uses the non-`_translated` names after first generation.

## Feature kill-switches

Almost every system can be disabled under `features:` without removing the jar. See [Feature toggles](feature-toggles.md).

Many toggles are also editable live with [`/serversettings`](../admin/server-settings.md).

## Reload behavior

- Prefer a full restart after changing database, Redis, or dependency-related settings.
- Some admin commands expose targeted reloads (e.g. `/opendonut reload`, `/clearlag reload`, alias editor reload, RTP zone reload).
- With PlugMan or PlugManX, reload the plugin by name: `/plugman reload OpenDonut`.
- GUI YAML edits usually need a restart or a feature-specific reload if available.

## Color codes

Most strings support:

- Legacy `&` codes (`&a`, `&l`, …)
- Hex colors `#RRGGBB` (and sometimes `&#RRGGBB` depending on the subsystem)

## Related

- [config.yml reference](config-yml.md)
- [Messages & GUIs](messages-and-guis.md)
- [Database](database.md)
- [Cross-server](cross-server.md)

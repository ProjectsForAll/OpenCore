# Player QoL

## Workbenches

Toggle: `features.workbenches-enabled`  
Permission: `donutsmpcore.workbench` (default true)

| Command | Opens |
|---------|-------|
| `/workbench <type>` | Typed station |
| `/craft` | Crafting table |
| `/anvil` | Anvil |
| `/stonecutter` | Stonecutter |
| `/smith` | Smithing table |
| `/grindstone` | Grindstone |
| `/loom` | Loom |
| `/cartography` | Cartography table |
| `/enchanting` | Enchanting table |

## Ender chest

Toggle: `features.enderchest-enabled` (**default false**)

Expands EC from 27 → 54 slots. Vanilla slots stay in vanilla data; extra slots store in DB. Disabling later preserves vanilla items.

```yaml
enderchest:
  title: "Ender Chest"
  cross-server-enabled: false   # needs Redis when true
```

Command: `/enderchest` (`/ec`, `/ender`) — `donutsmpcore.enderchest.use`

## Repair / rename / enchant

| Command | Permissions |
|---------|-------------|
| `/repair [hand\|all] [player]` | `repair.use`, `.all`, `.others` |
| `/rename <name>` / `clear` | `donutitems.rename` + style/color nodes |
| `/enchant <enchant> [level\|remove]` | `donutitems.enchant`, `.unsafe` |

## Trash

`/trashcan` (`/trash`) — `donutsmpcore.trash.use`

## Night vision

`/nv` — `donutsmpcore.nv`

## Recipes browser

Toggle: `features.recipes-enabled`  
`/recipes [refresh|<workstation>]` — `donutsmpcore.recipes` / `.refresh`

## Settings & profile

| Command | Toggle |
|---------|--------|
| `/settings` | Player preferences (e.g. respawn kit) |
| `/profile` | `features.profile-enabled` |

## Respawn kit & fixes

```yaml
features:
  respawn-kit-enabled: true
  bat-phantom-membrane-drops: false
```

Chainmail-on-respawn kit can be disabled globally or per-player via settings. Other fixes include GUI filter direction and sell-axe multiplier listeners.

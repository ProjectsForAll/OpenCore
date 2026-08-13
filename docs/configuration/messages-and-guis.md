# Messages & GUIs

## messages.yml

Player-facing strings for most systems. Supports `&` color codes and hex (`#RRGGBB`) in many entries.

Tips:

- Keep placeholders (`%player%`, `%amount%`, etc.) intact.
- After large edits, restart and spot-check the related command.
- Prefer editing a copy on staging first.
- `general.command-disabled` is shown when a player runs a command for a disabled OpenDonut module/feature.

## Store & guide menus

Root data-folder YAML (not under `guis/`):

| File | Feature |
|------|---------|
| `store.yml` | `/store` — ranks, credits, tags, web-store links |
| `guide.yml` | `/guide` — money, amethyst, shards/credits, RTP, rules |

Toggle with `commands.store` / `commands.guide` in `config.yml`. Item click actions: `none`, `close`, `back`, `open-menu`, `open-url`, `open-rules`, `command`, `message`.

## GUI YAML (`guis/`)

| File | Feature |
|------|---------|
| `helpgui.yml` | `/help` |
| `rulesgui.yml` | `/rules` |
| `spawngui.yml` | `/spawn` |
| `donuthomesgui.yml` | `/homes` |
| `donutrtpgui.yml` | `/rtp` |
| `donutauctiongui.yml` | `/ah` |
| `teamgui.yml` | `/team` |
| `statsgui.yml` | `/stats` |
| `settings.yml` | `/settings` |
| `sellhistorygui.yml` | `/sellhistory` |
| `afkzonesgui.yml` | `/afk` |
| `billfordgui.yml` | Billford trader |
| `mediarankgui.yml` | `/media` |
| `tpa/tpagui.yml` | TPA UI |
| `orders/ordersgui.yml` | `/order` |
| `shop/*.yml` | Shop categories |

Each file typically defines title, size, filler items, and slot → action bindings. Match material names to Paper 1.21 registries.

## Shop GUIs

Category files under `guis/shop/`:

- `shopgui.yml` — root shop
- `foodshop.yml`, `gearshop.yml`, `nethershop.yml`, `endshop.yml`, `redstoneshop.yml`
- `shardshop.yml` — shards store

Prefer `/shopeditor` for item edits when possible — see [In-game editors](../admin/editors.md).

## Crate rewards

`rewards/<type>craterewards.yml` — pools for each crate type. Editable with `/crateeditor`.

## Prices & multipliers

| File | Use |
|------|-----|
| `itemprices.yml` | Worth / sell fallback prices when the shop has no sell price |
| `sellmultiplier.yml` | Sell multi upgrade tiers |
| `leaderboards.yml` | LP group rewards for top ranks |

## Amethyst tools

`amethyst_tools.yml` configures timed admin-given tools (pickaxe, axe, sell-axe, shovel, bucket) and shard boosters granted via `/donutsmpcore give`.

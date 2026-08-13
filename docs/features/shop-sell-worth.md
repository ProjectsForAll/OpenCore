# Shop, sell & worth

## Feature toggles

```yaml
features:
  shop-enabled: true
  sell-enabled: true
  worth-enabled: true
  shop:
    use-real-max-stack-size: true
```

## Server shop

- `/shop` — category GUI (`guis/shop/`)
- `/shopeditor` — in-game editor
- `/shopaddhanditem` — add held item to a category

## Sell

- `/sell` — quick-sell GUI. Unit price comes from the virtual shop sell price when a matching money product can be sold; otherwise `itemprices.yml`.
- `/sellmulti` — upgrade sell multiplier (`sellmultiplier.yml`)
- `/sellhistory` — past sales (`guis/sellhistorygui.yml`)

The sell GUI is intentionally left without the shared GUI-builder shell so border panes are never sold. Decorative fillers are also stripped on close and excluded from pricing.

Sell-axe tools (amethyst tools) can interact with sell multipliers via dedicated listeners.

## Worth

- `/worth` — browse prices
- `worth.*` in `config.yml` controls lore injection in custom GUIs and metadata respect

```yaml
worth:
  show-in-custom-guis: true
  set-lore: true
  respect-metadata: true
```

Worth lore and `/sell` both go through `getPrice`. That method uses the shop first:

1. If a loaded virtual shop has a matching **item** product with a **money sell price** (`sell >= 0`), that unit price is used. NBT-strict products win over material-only matches. Shard-currency products are ignored.
2. Otherwise the price comes from `itemprices.yml`.

When `worth.respect-metadata` is true, only plain vanilla stacks (plus enchanted books matched by stored enchants) can be sold / show worth lore from the worth list. Shop sell prices still apply to stacks that match the shop product (including custom NBT when `compare-nbt` is on).

## Buy metadata

Shop products with a custom name, enchantments, or potion effects open the buy GUI with a full `ItemStack` template so purchases keep that metadata. `/shopeditor` and `/shopaddhanditem` persist enchantments and effects into the shop YAML.

## Admin tips

1. Price economy sinks carefully — shops + sell + AH can create loops.
2. Back up `itemprices.yml` before mass edits.
3. Prefer `/shopeditor` or `/shopaddhanditem` so item metadata is saved with the product.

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

- `/sell` — quick-sell GUI using `itemprices.yml`
- `/sellmulti` — upgrade sell multiplier (`sellmultiplier.yml`)
- `/sellhistory` — past sales (`guis/sellhistorygui.yml`)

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

## Admin tips

1. Price economy sinks carefully — shops + sell + AH can create loops.
2. Back up `itemprices.yml` before mass edits.
3. Prefer `/shopeditor` over raw YAML for item NBT accuracy.

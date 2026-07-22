# In-game editors

OpenDonut includes GUI editors so you can avoid hand-editing YAML for common content.

## Shop editor

```
/shopeditor [shop-file]
```

Permission: `donutcore.admin`

Edits shop category YAML under `guis/shop/`. You can also add the held item with `/shopaddhanditem`.

## Crate editor

```
/crateeditor
/crateadmin editor
```

Permission: `donutcore.admin`

Edits reward pools in `rewards/*craterewards.yml`. Companion commands:

- `/cratekeys <give|take|set|check> …`
- `/crateadmin removecrate|resetkeysall|types …`
- `/resetcratesall`

## Credits shop editor

```
/creditseditor
```

Permission: `donutcredits.admin`

Manage packages sold for credits.

## Alias editor

```
/aliaseditor [page|add|new|reload|<alias> …]
```

Permission: `donutalias.admin`

Create custom command aliases with optional custom tab completion. Players need `donutalias.use.<alias>` where applicable.

## Chat tags admin

```
/tag <create|grant|group> …
/tags   # player GUI
```

Permission for admin: `donuttags.admin`.

## Tips

1. Close the editor GUI cleanly so changes flush to disk.
2. Keep a backup of `guis/` and `rewards/` before large edits.
3. Restart if a file looks out of sync after a crash mid-edit.

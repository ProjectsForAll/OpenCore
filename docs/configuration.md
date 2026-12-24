# Configuration files

All files live in `plugins/OpenCore/`. `/opencore reload` re-reads them.

| File | What it holds |
|---|---|
| `config.yml` | Command switches (`commands:`) and every feature's settings. Keys added in new versions are written in on startup. |
| `features.yml` | The on/off switch of every feature, as a tree: each feature has an `enabled` key, and sub-features (`rtp.nether`, `leaderboards.ranks`) are on only while every feature above them is on. Also flipped live in `/serversettings`. Older installs have their flat `features:` switches moved here from `config.yml` automatically. |
| `database-config.yml` | Database connection settings (and, on a lobby, the survival servers' stats database under `stats-database`). Read only on startup. Older installs have theirs moved here from `config.yml` automatically. |
| `messages.yml` | Every player-facing message. `""` switches a message off; a list sends several lines. The `menus:` section holds the text of menus, items, holograms and chat prompts (names, lore, titles), including names of server settings, leaderboards, recipe stations, `/wipe` parts, sharded items and collection, slayer and progression categories. Bore, woodchopper and tool-enchant lore stays fixed, since existing items are matched by it. New keys are written in on startup. |
| `donutrtpconfig.yml` | RTP destinations (world, radii, shape, height range, biome filter). |
| `voting.yml` | Rewards for votes received by NuVotifier or azuvotifier, and vote parties. Rewards removed from it stay removed. |
| `leaderboards.yml` | LuckPerms group rewards for leaderboard positions. |
| `aliases.yml` | Custom command aliases (also edited with `/aliaseditor`). Lines use CMI's [specialized commands](https://www.zrips.net/cmi/commands/specialized/) (`asConsole!`, `perm:<node>!`, `delay! <seconds>`, ...) plus `delayMs! <millis>`. |
| `guide.yml`, `store.yml` | The `/guide` and `/store` menus. |
| `guis/*.yml` | Layouts for `/settings`, `/homes`, `/spawn`, `/rtp`, `/stats`, `/team`, the TPA menus, `/help`, `/rules`, `/media`, `/vote`. Items removed from these files stay removed. Every menu is drawn inside BOU's shell (black border, coloured corners picked from the title's colour), so keep buttons off the corner slots. |
| `custom-guis/*.yml` | Your own menus, one per file. See [Custom GUIs](#custom-guis). |
| `crates.yml` | Crate currencies and default prices per type, the menu info book and purchase lore, hologram settings and lines, and every crate's rewards. Crates or rewards removed from it stay removed. |
| `data/*.yml` | Plugin-managed data: spawns, crate blocks, warps, RTP zones, holograms, leaderboard rank holders. Edit with the commands rather than by hand. |
| `storage/opendonut.db` | The SQLite database (when `database.type: sqlite`). |

## Colours

Anywhere text is shown: `&a` codes, `&#RRGGBB` hex (bare `#RRGGBB` also works, but `&#RRGGBB` is what other plugins read through PlaceholderAPI), and MiniMessage tags
(`<gradient:#FF0000:#0000FF>text</gradient>`, `<bold>` ...).

## Database

In `database-config.yml`:

```yaml
database:
  type: sqlite          # or mysql (MySQL/MariaDB)
  table-prefix: "od_"
  sqlite-file: "opendonut.db"
  mysql:
    host: localhost
    port: 3306
    database: opendonut
    username: root
    password: ""
```

With MySQL, create the database first; OpenCore creates its tables. The connection pool,
SQLite and MySQL drivers come from BukkitOfUtils. Writes are queued on one background
thread, in order; `/opencore version` shows which engine is in use. Changes take effect
after a restart, not on `/opencore reload`.

## Menu item format

```yaml
some-item:
  material: DIAMOND
  slot: 13
  name: "#00FC88Title"
  lore:
    - "&7Line one"
  amount: 1
  glow: false
  leather-color: "FA409D"   # leather armour only
```

The info menus (`/help`, `/rules`, `/media`, `/guide`, `/store`) add an `action`:
`close`, `back`, `open-menu` (+ `menu`), `open-url` (+ `url`), `open-rules`,
`command` (+ `command`, run as the player) or `message` (+ `messages`).

## Custom GUIs

Each `.yml` file in `custom-guis/` is one menu, named after its file. `/customgui create <gui>`
writes a new one from the bundled example, `/customgui reload` applies edits and lists
mistakes in the console, and `/customgui open <gui> (player)` opens one, ignoring its
`permission`. The feature's switch is `custom-guis` in `features.yml`.

```yaml
title: "&#38C1FCShop"
rows: 3
commands: [shop, store]    # commands that open it
permission: ""             # "" = everyone, default = opencore.custom-guis.<gui>, or any node
border: true
items:
  diamond:
    material: DIAMOND
    slot: 13               # or slots: [10, "12-14"]
    name: "&#38C1FCDiamond"
    lore:
      - "&#FFFFFFPrice: $100"
      - "&#FFFFFFBalance: %opencore_money%"
    commands:
      - "moneycost:100?#! asConsole! give [playerName] diamond 1"
```

| Item key | Effect |
|---|---|
| `head` | A player's head instead of `material`, such as `%player%` |
| `custom-model-data` | Resource pack model number |
| `permission` | Only players with this permission see the item |
| `condition` | Only players who meet these `aliases.yml` conditions see the item, such as `hasmoney:500!` |
| `commands` | Lines run on any click, in the same format as `aliases.yml` |
| `left-commands`, `right-commands` | Lines run on that click only |
| `open-gui` | Opens another custom GUI |
| `open-url` | Closes the menu and sends a clickable link |
| `close` | `true` closes the menu |

The menu redraws after each click, so balances and conditions stay current. A command name
that another command already uses is not replaced, and the console says so.

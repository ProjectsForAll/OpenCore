# Admin commands

Requires elevated permissions (`donutcore.admin`, feature-specific admin nodes, or OP where defaulted).

## Core

| Command | Permission | Usage |
|---------|------------|-------|
| `/donutsmpcore` (`/dsc`) | `donutcore.admin` | Reload helpers, give amethyst tools, crate placement helpers, order admin ops |
| `/serversettings` | `donutsmpcore.serversettings` | Live toggle GUI for `features.*` and related flags |

Extra aliases for `/donutsmpcore` can be set under `command-aliases` in `config.yml`.

## Spawns & world

| Command | Permission | Usage |
|---------|------------|-------|
| `/setspawn` | `donutcore.admin` | `/setspawn <location\|wand> [name]` |
| `/donutcorewand` | `donutcore.admin` | Spawn selection wand |
| `/rtpzone` | `donutcore.admin` | `/rtpzone [delete\|reload\|info\|help]` |
| `/donutwg` | `donutworldguard.admin` | WorldGuard helper tool |
| `/afkzonewand` | `donutcore.admin` | AFK zone wand |
| `/afkzone` | `donutcore.admin` | `/afkzone <setlocation\|remove> <id>` |

## Economy & shops

| Command | Permission | Usage |
|---------|------------|-------|
| `/eco` | `donutcore.admin` | Economy admin |
| `/shopaddhanditem` | `donutcore.admin` | Add held item to a shop category |
| `/shopeditor` | `donutcore.admin` | `/shopeditor [shop-file]` |
| `/shards` | (admin subcommands) | `give` / `take` / `set` / `reset` |
| `/creditseditor` | `donutcredits.admin` | Edit credits shop |
| `/credits` admin subcmds | `donutcredits.admin` | `set` / `add` / `remove` |
| `/billford` | `donutbillford.admin` | Billford admin |
| `/spawnbillfordnpc` | `donutbillford.npc.admin` | Place NPC |
| `/removebillfordnpc` | `donutbillford.npc.admin` | Remove NPC |

## Crates

| Command | Permission | Usage |
|---------|------------|-------|
| `/cratekeys` | `donutcore.admin` | `/cratekeys <give\|take\|set\|check> <player> <type> [amount]` |
| `/crateadmin` (`/ca`) | `donutcore.admin` | Remove crates, reset keys, editor, types |
| `/crateeditor` | `donutcore.admin` | In-game reward editor |
| `/resetcratesall` | `donutcore.admin` | Reset all crate locations/holograms |

## Progression / collections sync

| Command | Permission | Usage |
|---------|------------|-------|
| `/progsyncstats` | `donutsmpcore.progression.syncstats` | Sync vanilla stats → progression |
| `/collsyncstats` | `donutsmpcore.collections.syncstats` | Sync vanilla stats → collections |
| `/progression` admin | `donutsmpcore.progression.admin` | Manage stars/skills |
| `/withertoggle` | `donutsmpcore.withertoggle` | `/withertoggle <on\|off\|status\|temp> [duration]` — block wither spawns |
| `/explosiontoggle` | `donutsmpcore.explosiontoggle` | `/explosiontoggle <on\|off\|status\|temp> [duration]` — block all explosions |

## Display & content

| Command | Permission | Usage |
|---------|------------|-------|
| `/tag` | `donuttags.admin` | `/tag <create\|grant\|group> …` |
| `/aliaseditor` | `donutalias.admin` | Custom command aliases |
| `/leaderboard` | (admin subcmds) | `spawn` / `holotp` / `remove` / `refresh` / `info` |
| `/streamer` | `donutcc.live.streamer` | `/streamer <add\|remove\|list>` |
| `/recipes refresh` | `donutsmpcore.recipes.refresh` | Refresh recipe cache |

## Claims admin

| Permission | Effect |
|------------|--------|
| `donutsmpcore.claims.admin` | Bypass claim protection + admin tools |

## Punishments

Covered in [Staff commands](staff.md) — `/offend`, `/unban`.

## Suggested admin workflow

1. `/serversettings` — enable only needed features  
2. `/setspawn` — hub/spawn points  
3. `/shopeditor` + `/crateeditor` — economy loops  
4. `/leaderboard spawn` — hologram boards  
5. LuckPerms groups for homes (`donuthomes.<n>`) and auction limits  
6. Restart after DB / Redis changes  

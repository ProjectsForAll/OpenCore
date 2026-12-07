# Commands & permissions

Generated from `plugin.yml`. Argument notation: `<x>` is required, `(x)` is optional, `(<a>|<b>)` is an optional slot with alternatives.

Commands that belong to a feature answer "This command is currently disabled." while that feature's toggle is off (see `/serversettings`).

## Player commands

| Command | Aliases | Permission | Description |
|---|---|---|---|
| `/settings` | - | - | Open your personal settings |
| `/balance (player)` | bal, money | - | Check a balance |
| `/pay <player> <amount>` | - | - | Pay another player |
| `/baltop (page)` | - | - | View the richest players |
| `/shards (<target> (get\|<add\|set\|remove> <amount>))` | - | `opencore.shards.admin` for add/set/remove | View shards, or manage a player's shards |
| `/credits (<target> (get\|<add\|set\|remove> <amount>)\|pay <player> <amount>\|ask <player> <amount>\|accept\|deny)` | credit | `opencore.credits.admin` for add/set/remove | View, send or request credits, or manage a player's credits |
| `/healplate` | - | - | Recharge the healplate armor you are wearing with shards |
| `/gems (<target> (get\|<add\|set\|remove> <amount>))` | `gem` | `opencore.gems.admin` for add/set/remove | View gems, or manage a player's gems |
| `/votecredits (<target> (get\|<add\|set\|remove> <amount>))` | - | `opencore.votecredits.admin` for add/set/remove | View vote credits, or manage a player's vote credits |
| `/creditshop` | - | - | Open the credits shop |
| `/gift <player>` | - | `opencore.credits.gift` | Gift a rank or chat tag to another player with credits |
| `/tags` | - | - | Choose your chat tag |
| `/homes (player)` | - | - | Open your homes menu, or another player's homes (`opencore.homes.others`) |
| `/home <home>` | - | - | Teleport to one of your homes by number or name |
| `/homeother <player> <home>` | - | `opencore.homes.others` | Teleport to another player's home by number or name |
| `/sethome (name)` | - | - | Save a home in the next free slot, optionally with a name |
| `/delhome <number\|name>` | - | - | Delete a home by number or name |
| `/spawn (spawn-id)` | - | - | Teleport to the main spawn, or to a spawn by id |
| `/spawns` | - | - | Open the spawn menu |
| `/mainspawn` | - | - | Teleport to the main spawn |
| `/warp (name)` | warps | - | Warp to a preset location |
| `/ffa` | - | - | Teleport to a random FFA arena spawn |
| `/order (create (<amount> <price each> (item))\|mine)` | `/orders` | - | Browse buy orders, post one (held item if none named), or manage your own |
| `/back (<player> (target)\|<n> <player> (target))` | - | `opencore.back.use.back` | Return to a previous location |
| `/dback (<player> (target))` | - | `opencore.back.use.death` | Return to your last death location |
| `/tpa <player>` | - | - | Ask to teleport to a player |
| `/tpahere <player>` | - | - | Ask a player to teleport to you |
| `/tpaccept (player)` | - | - | Accept a teleport request |
| `/tpdeny (player)` | - | - | Deny a teleport request |
| `/tpacancel (player)` | - | - | Cancel your outgoing teleport requests |
| `/tpauto` | - | - | Toggle accepting teleport requests automatically |
| `/rtp (<world> (quadrant))` | - | `opencore.rtp.use` | Random teleport to a quadrant of a world |
| `/team (subcommand)` | t, teams | - | Team menu and management |
| `/msg <player> <message>` | tell, w, whisper, pm, dm | - | Send a private message |
| `/reply <message>` | r | - | Reply to your last private message |
| `/afk` | - | `opencore.afk` | Toggle AFK |
| `/stats (player)` | statistics, stat | - | View player statistics |
| `/leaderboards (board)` | - | - | Open the leaderboards |
| `/leaderboard (spawn\|remove\|refresh\|info\|holotp)` | - | - | Open the leaderboards, or manage leaderboard holograms (admin) |
| `/profile (player)` | playerprofile | - | View a player's profile |
| `/playtime (player)` | pt, playtimes | `opencore.playtime` | View playtime |
| `/playtimetop` | pttop, topplaytime, playtimelb | `opencore.playtime` | The playtime leaderboard |
| `/enderchest (player)` | ec, ender | `opencore.enderchest.use` | Open your ender chest (or another player's) |
| `/reports <player> <reason>` | report | - | Report a player to staff |
| `/repair (hand\|all) (player)` | - | `opencore.repair.use` | Repair the held item, or everything |
| `/rename <name> \| /rename clear` | itemname, renameitem | `opencore.items.rename` | Rename the held item |
| `/enchant <enchantment> (level\|remove)` | enchantment, enchantitem | `opencore.items.enchant` | Enchant the held item (also takes the custom enchants `veinmining` and `replanting`) |
| `/trashcan` | trash | `opencore.trash.use` | Throw items away |
| `/workbench <type>` | workbenches | `opencore.workbench` | Open a virtual workstation |
| `/craft` | - | `opencore.workbench` | Open a crafting table |
| `/anvil` | - | `opencore.workbench` | Open an anvil |
| `/stonecutter` | - | `opencore.workbench` | Open a stonecutter |
| `/smith` | smithing | `opencore.workbench` | Open a smithing table |
| `/grindstone` | - | `opencore.workbench` | Open a grindstone |
| `/loom` | - | `opencore.workbench` | Open a loom |
| `/cartography` | - | `opencore.workbench` | Open a cartography table |
| `/enchanting` | etable | `opencore.workbench` | Open an enchanting table |
| `/nv` | nightvision | `opencore.nv` | Toggle night vision |
| `/ping (player)` | - | - | Check your ping or another player's |
| `/time get (days\|12hr\|24hr\|ticks\|full)` | - | `opencore.time` | Show the world's time |
| `/discord` | dc | - | Show the Discord link |
| `/help` | - | - | Server information |
| `/rules` | - | - | Server rules |
| `/media` | - | - | Media rank information |
| `/guide` | - | - | Server guide |
| `/store` | - | - | Server store |
| `/recipes (workstation\|refresh)` | recipe | `opencore.recipes` | Browse server recipes |
| `/imlive <link> (streamer)` | live, golive | - | Announce that you are live |
| `/nick <display> (player) \| /nick reset (player)` | - | `opencore.nick.use` | Set a nickname |

## Staff & admin commands

| Command | Aliases | Permission | Description |
|---|---|---|---|
| `/eco <give\|take\|set\|reset> <player> (amount)` | economy | `opencore.admin` | Economy admin |
| `/creditseditor` | - | `opencore.credits.admin` | Edit the credits shop |
| `/tag <create\|set\|remove\|grant\|revoke\|list\|group> ...` | - | `opencore.tags.admin` | Manage chat tags |
| `/setspawn <location\|wand\|region\|max\|remove\|list> (spawn-id) (amount)` | - | `opencore.admin` | Manage spawn points |
| `/customenchant <custom-enchantment> <get\|apply\|remove> (level)` | - | `opencore.customenchant.admin` | Get a custom enchant book, or apply/remove one on the held tool (level defaults to 1) |
| `/setcrate <vote\|gem\|shard> <crate-name>` | - | `opencore.crates.admin` | Make the next block you break or click a crate |
| `/delcrate` | - | `opencore.crates.admin` | Remove the crate at the next block you break or click |
| `/setmainspawn` | - | `opencore.admin` | Set the main spawn to your location |
| `/mainspawnjoin` | - | `opencore.admin` | Toggle sending players to the main spawn on every join |
| `/donutcorewand` | - | `opencore.admin` | Get the selection wand |
| `/setwarp <name> (permission)` | - | `opencore.admin` | Create or move a warp at your location |
| `/delwarp <name>` | - | `opencore.admin` | Delete a warp |
| `/rtpzone <create <id> (destination)\|delete <id>\|list\|info\|reload\|wand>` | - | `opencore.admin` | Manage RTP zones |
| `/ffa <set <id>\|remove <id>\|add\|go <id>\|list>` | - | `opencore.ffa.admin` | Manage FFA spawns (ids start at 1; `set` past the end appends, `remove` moves later spawns down) |
| `/ffa region <wand\|pos1 (region-id)\|pos2 (region-id)>` | - | `opencore.ffa.admin` | Get the selection wand or set a selection corner at your feet (with a region id, move that region's corner) |
| `/ffa region <create\|redefine\|delete\|select\|info> <region-id>` / `/ffa region list` | - | `opencore.ffa.admin` | Manage FFA regions; `select` makes the region your WorldEdit and wand selection |
| `/ffa region edit <region-id> setting <setting> <value>` | - | `opencore.ffa.admin` | Change an FFA region setting |
| `/ffa region set-void-y <void-y>` | - | `opencore.ffa.admin` | Players at or below this y in or under any FFA region die instantly; `unset` turns it off |
| `/cmihomes (player) \| /cmihomes import <player\|all>` | - | `opencore.homes.cmi` | View or import homes from a legacy CMI database |
| `/donuthomes import cmi (<player>\|all)` | - | `opencore.homes.cmi` | Import every player's CMI homes, or one player's |
| `/heal (player)` | - | `opencore.staff.heal` | Heal yourself or another player |
| `/feed (player)` | - | `opencore.staff.feed` | Feed yourself or another player |
| `/extinguish (player)` | - | `opencore.staff.extinguish` | Extinguish yourself or another player |
| `/air (player)` | - | `opencore.staff.air` | Restore air for yourself or another player |
| `/fly ((true\|false)\|<player> (true\|false))` | - | `opencore.staff.fly` | Toggle flight, or set it with `true`/`false`. Toggles from whether the player may fly right now |
| `/flyspeed <1-10> (player)` | - | `opencore.staff.flyspeed` | Set fly speed (1-10) |
| `/god (player)` | - | `opencore.staff.god` | Toggle god mode (mobs also stop targeting the player) |
| `/notarget (target)` | - | `opencore.staff.notarget` | Toggle whether mobs target the player |
| `/time set <time> (-s\|-f\|-sf\|-fs)` | - | `opencore.time.set` | Change the world's time, smoothly by default (see Time in features) |
| `/time <add\|remove> <amount> (-s\|-f\|-sf\|-fs)` | - | `opencore.time.set` | Move the world's time forward or back |
| `/noon` `/midnight` `/day` `/dawn` `/morning` `/sundown` `/dusk` `(-s\|-f\|-sf\|-fs)` | - | `opencore.time.set` | `/time set` that time |
| `/gmc (player)` | - | `opencore.staff.gamemode` | Creative mode |
| `/gms (player)` | - | `opencore.staff.gamemode` | Survival mode |
| `/gma (player)` | - | `opencore.staff.gamemode` | Adventure mode |
| `/gmsp (player)` | - | `opencore.staff.gamemode` | Spectator mode |
| `/tp <target> (player) \| /tp <x> <y> <z> (yaw) (pitch)` | - | `opencore.staff.tp` | Teleport to a player or coordinates |
| `/tpo <target> (player)` | - | `opencore.staff.tp` | Teleport to a player or coordinates |
| `/tphere <player>` | - | `opencore.staff.tphere` | Teleport a player to you |
| `/tpohere <player>` | - | `opencore.staff.tphere` | Teleport a player to you |
| `/tppos (player) <x> <y> <z> (yaw) (pitch)` | - | `opencore.staff.tppos` | Teleport to coordinates |
| `/tpopos (player) <x> <y> <z> (yaw) (pitch)` | - | `opencore.staff.tppos` | Teleport to coordinates |
| `/jump` | - | `opencore.staff.jump` | Teleport onto the block you are looking at |
| `/top` | - | `opencore.staff.top` | Teleport to the highest block above you |
| `/down` | - | `opencore.staff.down` | Teleport down one floor |
| `/upper` | up | `opencore.staff.upper` | Teleport up one floor |
| `/i <item> (amount) (player)` | - | `opencore.staff.item` | Give items |
| `/hat (player)` | - | `opencore.staff.hat` | Wear the held item, or a player's head |
| `/head (player)` | skull | `opencore.staff.head` | Get a player's head |
| `/freeze <player>` | - | `opencore.staff.freeze` | Freeze or unfreeze a player |
| `/sudo <player> <command...> \| /sudo <player> c:<message>` | - | `opencore.staff.sudo` | Make a player run a command or chat |
| `/broadcast <message>` | bc, bcast | `opencore.staff.broadcast` | Broadcast a message |
| `/near (distance)` | - | `opencore.staff.near` | List nearby players |
| `/findplayer <player>` | fp, locate, locateplayer | `opencore.staff.findplayer` | Find where a player is |
| `/kill <player>` | - | `opencore.kill` | Kill a player (after confirming) |
| `/wipe <player>` | - | `opencore.admin.wipe` | Reset a player's data |
| `/invsee <player>` | inv, cinv, oi | `opencore.staff.invsee` | View and edit a player's inventory |
| `/donutinvs restore <player>` | - | `opencore.invs.restore` | Restore inventory backups |
| `/offend <player> <reason> (time)` | - | `opencore.punishments.offend` | Ban a player |
| `/unban <player\|banid>` | unoffend | `opencore.punishments.unban` | Lift a ban by player or ban id |
| `/seereports` | - | `opencore.seereports` | View open player reports |
| `/opencore <reload\|version>` | opencore, dsc | `opencore.admin` | OpenCore admin |
| `/opencore admin permissions list (<page>)` | opencore, dsc | `opencore.permissions.view` and `opencore.commands.admin.permissions.list` | List every declared OpenCore permission with its default, a page at a time; click one to copy it |
| `/opencore admin permissions gui <luckperms-group\|luckperms-player>` | opencore, dsc | `opencore.permissions.view` and `opencore.commands.admin.gui` | Needs LuckPerms. Opens a menu to set any OpenCore permission on a group (checked first) or player: left-click sets true or false, right-click unsets |
| `/serversettings` | ssettings, livesettings | `opencore.serversettings` | Server settings and live feature toggles |
| `/maintenance <on (kick message)\|off\|status>` | - | `opencore.maintenance` | Turn maintenance mode on or off |
| `/maintenance users <add\|remove> <player-name\|player-uuid>` | - | `opencore.maintenance` | Edit the maintenance allow list |
| `/streamer <add\|remove\|list> (player)` | streamers | `opencore.cc.live.streamer` | Manage registered streamers |
| `/aliaseditor (list (page)\|info <alias>\|add <alias> <line>\|set <alias> <line#> <line>\|remove <alias> (line#)\|toggle <alias>\|perm <alias> <node\|default\|none>\|tab <alias> <suggestions\|none>\|reload)` | - | `opencore.alias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |
| `/placeholders (<page>\|<search> (page))` | - | `opencore.placeholders` | List every `%opencore_*%` placeholder with your own value; click one to copy it |

## Permissions

Every node starts with `opencore.`. The `donut*` and `opendonut.*` nodes from before the
rename still work, so existing LuckPerms groups need no changes:

| Former node | Now |
|---|---|
| `donutsmpcore.<rest>`, `donutcore.<rest>`, `opendonut.<rest>` | `opencore.<rest>` |
| `donuthomes.<rest>`, `donutrtp.<rest>`, `donutback.<rest>`, ... | `opencore.homes.<rest>`, `opencore.rtp.<rest>`, `opencore.back.<rest>`, ... |

The second row covers `donutalias`, `donutback`, `donutcc`, `donutcredits`, `donuthomes`,
`donutinvs`, `donutitems`, `donutlobby`, `donutpunishments`, `donutrtp` and `donuttags`.
Wildcards such as `donutsmpcore.*` work too, and so do denials: a negated `donutrtp.use` still
blocks `/rtp` even though `opencore.rtp.use` defaults to true. Otherwise a node set under its
`opencore.` name wins over a former name. A former name counts only when it is granted or
denied, so operators do not pick up `default: false` nodes through it.

Declared defaults (anything not listed defaults to operators). `opencore.homes.<N>` grants N homes; the highest granted N up to 100 wins. `opencore.tags.tag.<id>` and `opencore.tags.group.<group>` unlock chat tags. `opencore.lobby.doublejump.max.<N>` sets double jumps per air time. `opencore.items.rename.color.<name>` / `opencore.items.rename.style.<name>` unlock rename formatting; `opencore.items.enchant.<name>` set to false blocks one enchantment.

| Permission | Default | Description |
|---|---|---|
| `opencore.admin` | op | OpenCore admin commands |
| `opencore.permissions.view` | false | Needed for both `/opencore admin permissions` subcommands |
| `opencore.commands.admin.permissions.list` | false | `/opencore admin permissions list` (with `opencore.permissions.view`) |
| `opencore.commands.admin.gui` | false | `/opencore admin permissions gui` (with `opencore.permissions.view`) |
| `opencore.rtp.use` | true | Use /rtp |
| `opencore.rtp.bypass-cooldown` | op | Skip the /rtp cooldown |
| `opencore.rtp.bypass-charges` | op | Use /rtp without spending RTP charges |
| `opencore.rtp.charges.max.<n>` | - | Set the player's max RTP charges to `<n>` (replaces `rtp.charges.default-max`) |
| `opencore.respawnrtp.bypass` | false | Respawn normally instead of being sent to a random location |
| `opencore.teleport.bypass-warmup` | op | Teleport without the stand-still countdown |
| `opencore.combat.bypass` | false | Ignore combat tag command and teleport blocks, and log out safely |
| `opencore.afk` | true | Use /afk |
| `opencore.playtime` | true | Use /playtime and /playtimetop |
| `opencore.playtime.others` | true | View another player's playtime |
| `opencore.stats.others` | true | View another player's /stats |
| `opencore.profile.homes` | op | See another player's home locations on their /profile |
| `opencore.enderchest.use` | true | Open your ender chest with /ec |
| `opencore.enderchest.others` | op | View another player's ender chest |
| `opencore.enderchest.edit` | op | Edit another player's ender chest, including while they are offline |
| `opencore.repair.use` | true | Repair the held item |
| `opencore.repair.all` | false | Repair everything in your inventory |
| `opencore.repair.others` | false | Repair another player's items |
| `opencore.trash.use` | false | Use /trashcan |
| `opencore.workbench` | true | Open virtual workstations |
| `opencore.nv` | op | Toggle night vision |
| `opencore.recipes` | true | Browse recipes |
| `opencore.recipes.refresh` | op | Re-read the recipe list |
| `opencore.chat.color` | op | Use colour codes in chat and private messages |
| `opencore.msg.bypass` | op | Message players who turned private messages off |
| `opencore.msg.spy` | false | See every private message |
| `opencore.nick.use` | false | Set your own nickname |
| `opencore.nick.others` | false | Set another player's nickname |
| `opencore.nick.color` | false | Use colour codes in nicknames |
| `opencore.shards.admin` | op | Add, set and remove shards |
| `opencore.credits.use` | true | View credits and open /creditshop |
| `opencore.credits.pay` | true | Pay and request credits |
| `opencore.credits.gift` | true | Gift ranks and chat tags to other players with /gift |
| `opencore.credits.admin` | false | Manage credits and the credits shop |
| `opencore.tags.admin` | false | Manage chat tags |
| `opencore.back.use.back` | true | Use /back |
| `opencore.back.use.death` | true | Use /dback |
| `opencore.back.others` | op | Use another player's back locations |
| `opencore.back.teleportothers` | op | Send another player to a back location |
| `opencore.homes.cmi` | false | View and import legacy CMI homes (`/cmihomes`, `/donuthomes`) |
| `opencore.homes.others` | op | View another player's homes and teleport to them (`/homes <player>`, `/homeother`) |
| `opencore.homes.unlimited` | false | Unlimited homes |
| `opencore.homes.1` | true | Allow 1 home |
| `opencore.homes.2` | false | Allow 2 homes |
| `opencore.homes.3` | false | Allow 3 homes |
| `opencore.homes.4` | false | Allow 4 homes |
| `opencore.homes.5` | false | Allow 5 homes |
| `opencore.homes.10` | false | Allow 10 homes |
| `opencore.homes.25` | false | Allow 25 homes |
| `opencore.homes.50` | false | Allow 50 homes |
| `opencore.homes.100` | false | Allow 100 homes |
| `opencore.lobby.doublejump.max.1` | true | One double jump per air time where double jump is allowed |
| `opencore.items.rename` | true | Rename the held item |
| `opencore.items.rename.color.hex` | false | Use hex colours in /rename |
| `opencore.items.enchant` | op | Enchant the held item |
| `opencore.items.enchant.unsafe` | false | Enchant above vanilla levels or onto items that do not fit |
| `opencore.staff.others` | false | Use staff commands on other players |
| `opencore.staff.invsee.edit` | false | Edit inventories opened with /invsee |
| `opencore.staff.invsee.preventmodify` | false | Stop other staff editing your inventory through /invsee |
| `opencore.staff.invsee.location` | false | See and teleport to a player's location from /invsee |
| `opencore.staff.findplayer` | op | Use /findplayer |
| `opencore.seereports` | op | See and manage player reports |
| `opencore.punishments.offend` | op | Ban players |
| `opencore.punishments.unban` | op | Unban players |
| `opencore.invs.restore` | false | Restore inventory backups |
| `opencore.serversettings` | op | Change server settings and toggle features live with /serversettings |
| `opencore.ffa.admin` | op | Manage FFA spawns and regions with /ffa |
| `opencore.orders.admin` | op | Cancel any player's order from the order menu (shift-right-click), refunding its owner |
| `opencore.orders.limit.<n>` | - | Set the player's order slots to `<n>` (replaces `orders.default-limit`) |
| `opencore.maintenance` | op | Use /maintenance |
| `opencore.maintenance.bypass` | op | Not kicked when maintenance mode is turned on |
| `opencore.cc.live.go-live` | false | Announce yourself as live |
| `opencore.cc.live.go-live.others` | op | Announce another streamer as live |
| `opencore.cc.live.streamer` | op | Manage streamers |
| `opencore.alias.admin` | false | Manage aliases |


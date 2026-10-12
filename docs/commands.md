# Commands & | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |issions

Generated from `plugin.yml`. Argument notation: `<x>` is required, `(x)` is optional, `(<a>|<b>)` is an optional slot with alternatives.

Commands that belong to a feature answer "This command is currently disabled." while that feature's | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | is off (see `/serversettings`).

## Player commands

| Command | Aliases | Permission | Description |
|---|---|---|---|
| `/| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |tings` | - | - | Open your personal settings |
| `/balance (player)` | bal, money | - | Check a balance |
| `/pay <player> <amount>` | - | - | Pay another player |
| `/baltop (page)` | - | - | View the richest players |
| `/shards (player) \| /shards pay <player> <amount>` | - | - | View shards or send them to a player |
| `/credits (get <player>\|pay <player> <amount>\|ask <player> <amount>\|accept\|deny)` | credit | - | View, send or request credits |
| `/crates` | - | - | Buy playtime and sharded crate tokens |
| `/healplate` | - | - | Recharge the healplate armor you are wearing with shards |
| `/gems (<target> (get\|<| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|set\|remove> <amount>))` | `gem` | `opendonut.gems.admin` for add/set/remove | View gems, or manage a player's gems |
| `/votecredits (<target> (get\|<| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|set\|remove> <amount>))` | - | `opendonut.votecredits.admin` for add/set/remove | View vote credits, or manage a player's vote credits |
| `/creditshop` | - | - | Open the credits shop |
| `/gift <player>` | - | `donutcredits.gift` | Gift a rank or chat tag to another player with credits |
| `/tags` | - | - | Choose your chat tag |
| `/homes (name\|number)` | home | - | Open your homes, or teleport with /home <name|number> |
| `/| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |home (name)` | - | - | Save a home in the next free slot, optionally with a name |
| `/delhome <number\|name>` | - | - | Delete a home by number or name |
| `/spawn (spawn-id)` | - | - | Teleport to the main spawn, or to a spawn by id |
| `/spawns` | - | - | Open the spawn menu |
| `/mainspawn` | - | - | Teleport to the main spawn |
| `/warp (name)` | warps | - | Warp to a pre| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | location |
| `/ffa` | - | - | Teleport to a random FFA arena spawn |
| `/back (<player> (target)\|<n> <player> (target))` | - | `donutback.use.back` | Return to a previous location |
| `/dback (<player> (target))` | - | `donutback.use.death` | Return to your last death location |
| `/tpa <player>` | - | - | Ask to teleport to a player |
| `/tpahere <player>` | - | - | Ask a player to teleport to you |
| `/tpaccept (player)` | - | - | Accept a teleport request |
| `/tpdeny (player)` | - | - | Deny a teleport request |
| `/tpacancel (player)` | - | - | Cancel your outgoing teleport requests |
| `/tpauto` | - | - | Toggle accepting teleport requests automatically |
| `/rtp (<world> (quadrant))` | - | `donutrtp.use` | Random teleport to a quadrant of a world |
| `/team (subcommand)` | t, teams | - | Team menu and management |
| `/msg <player> <message>` | tell, w, whisper, pm, dm | - | Send a private message |
| `/reply <message>` | r | - | Reply to your last private message |
| `/afk` | - | `donutsmpcore.afk` | Toggle AFK |
| `/stats (player)` | statistics, stat | - | View player statistics |
| `/leaderboards (board)` | - | - | Open the leaderboards |
| `/leaderboard (spawn\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|refresh\|info\|holotp)` | - | - | Open the leaderboards, or manage leaderboard holograms (admin) |
| `/profile (player)` | playerprofile | - | View a player's profile |
| `/playtime (player)` | pt, playtimes | `donutsmpcore.playtime` | View playtime |
| `/playtimetop` | pttop, topplaytime, playtimelb | `donutsmpcore.playtime` | The playtime leaderboard |
| `/enderchest (player)` | ec, ender | `donutsmpcore.enderchest.use` | Open your ender chest (or another player's) |
| `/reports <player> <reason>` | report | - | Report a player to staff |
| `/repair (hand\|all) (player)` | - | `donutsmpcore.repair.use` | Repair the held item, or everything |
| `/rename <name> \| /rename clear` | itemname, renameitem | `donutitems.rename` | Rename the held item |
| `/enchant <enchantment> (level\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |)` | enchantment, enchantitem | `donutitems.enchant` | Enchant the held item (also takes the custom enchants `veinmining` and `replanting`) |
| `/trashcan` | trash | `donutsmpcore.trash.use` | Throw items away |
| `/workbench <type>` | workbenches | `donutsmpcore.workbench` | Open a virtual workstation |
| `/craft` | - | `donutsmpcore.workbench` | Open a crafting | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |le |
| `/anvil` | - | `donutsmpcore.workbench` | Open an anvil |
| `/stonecutter` | - | `donutsmpcore.workbench` | Open a stonecutter |
| `/smith` | smithing | `donutsmpcore.workbench` | Open a smithing | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |le |
| `/grindstone` | - | `donutsmpcore.workbench` | Open a grindstone |
| `/loom` | - | `donutsmpcore.workbench` | Open a loom |
| `/cartography` | - | `donutsmpcore.workbench` | Open a cartography | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |le |
| `/enchanting` | e| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |le | `donutsmpcore.workbench` | Open an enchanting table |
| `/nv` | nightvision | `donutsmpcore.nv` | Toggle night vision |
| `/ping (player)` | - | - | Check your ping or another player's |
| `/time get (days\|12hr\|24hr\|ticks\|full)` | - | `donutsmpcore.time` | Show the world's time |
| `/discord` | dc | - | Show the Discord link |
| `/help` | - | - | Server | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |rmation |
| `/rules` | - | - | Server rules |
| `/media` | - | - | Media rank | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |rmation |
| `/guide` | - | - | Server guide |
| `/store` | - | - | Server store |
| `/recipes (workstation\|refresh)` | recipe | `donutsmpcore.recipes` | Browse server recipes |
| `/imlive <link> (streamer)` | live, golive | - | Announce that you are live |
| `/nick <display> (player) \| /nick re| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | (player)` | - | `donutsmpcore.nick.use` | Set a nickname |

## Staff & admin commands

| Command | Aliases | Permission | Description |
|---|---|---|---|
| `/eco <give\|take\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|reset> <player> (amount)` | economy | `donutcore.admin` | Economy admin |
| `/creditseditor` | - | `donutcredits.admin` | Edit the credits shop |
| `/tag <create\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|remove\|grant\|revoke\|list\|group> ...` | - | `donuttags.admin` | Manage chat tags |
| `/| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |spawn <location\|wand\|region\|max\|remove\|list> (spawn-id) (amount)` | - | `donutcore.admin` | Manage spawn points |
| `/customenchant <custom-enchantment> <get\|apply\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |> (level)` | - | `opendonut.customenchant.admin` | Get a custom enchant book, or apply/remove one on the held tool (level defaults to 1) |
| `/| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |crate <vote\|gem\|shard> <crate-name>` | - | `opendonut.crates.admin` | Make the next block you break or click a crate |
| `/cratetoken <gem\|shard> <| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|remove\|get> (<amount> (player)\|<player> (amount))` | - | `opendonut.crates.admin` | Show, add or remove crate tokens for a player (defaults to yourself) |
| `/delcrate` | - | `opendonut.crates.admin` | Remove the crate at the next block you break or click |
| `/| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |mainspawn` | - | `donutcore.admin` | Set the main spawn to your location |
| `/mainspawnjoin` | - | `donutcore.admin` | Toggle sending players to the main spawn on every join |
| `/donutcorewand` | - | `donutcore.admin` | Get the selection wand |
| `/| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |warp <name> (permission)` | - | `donutcore.admin` | Create or move a warp at your location |
| `/delwarp <name>` | - | `donutcore.admin` | Delete a warp |
| `/rtpzone <create <id> (destination)\|delete <id>\|list\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|reload\|wand>` | - | `donutcore.admin` | Manage RTP zones |
| `/ffa <| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | <id>\|remove <id>\|add\|go <id>\|list>` | - | `donutsmpcore.ffa.admin` | Manage FFA spawns (ids start at 1; `set` past the end appends, `remove` moves later spawns down) |
| `/ffa region <wand\|pos1 (region-id)\|pos2 (region-id)>` | - | `donutsmpcore.ffa.admin` | Get the selection wand or | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | a selection corner at your feet (with a region id, move that region's corner) |
| `/ffa region <create\|redefine\|delete\|select\|| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |> <region-id>` / `/ffa region list` | - | `donutsmpcore.ffa.admin` | Manage FFA regions; `select` makes the region your WorldEdit and wand selection |
| `/ffa region edit <region-id> | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |ting <setting> <value>` | - | `donutsmpcore.ffa.admin` | Change an FFA region setting |
| `/ffa region | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |-void-y <void-y>` | - | `donutsmpcore.ffa.admin` | Players at or below this y in or under any FFA region die instantly; `unset` turns it off |
| `/cmihomes (player) \| /cmihomes import <player\|all>` | - | `donuthomes.cmi` | View or import homes from a legacy CMI da| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |ase |
| `/donuthomes import cmi (<player>\|all)` | - | `donuthomes.cmi` | Import every player's CMI homes, or one player's |
| `/heal (player)` | - | `donutsmpcore.staff.heal` | Heal yourself or another player |
| `/feed (player)` | - | `donutsmpcore.staff.feed` | Feed yourself or another player |
| `/extinguish (player)` | - | `donutsmpcore.staff.extinguish` | Extinguish yourself or another player |
| `/air (player)` | - | `donutsmpcore.staff.air` | Restore air for yourself or another player |
| `/fly (player)` | - | `donutsmpcore.staff.fly` | Toggle flight |
| `/flyspeed <1-10> (player)` | - | `donutsmpcore.staff.flyspeed` | Set fly speed (1-10) |
| `/god (player)` | - | `donutsmpcore.staff.god` | Toggle god mode (mobs also stop targeting the player) |
| `/notarget (target)` | - | `donutsmpcore.staff.notarget` | Toggle whether mobs target the player |
| `/time | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | <time> (-s\|-f\|-sf\|-fs)` | - | `donutsmpcore.time.set` | Change the world's time, smoothly by default (see Time in features) |
| `/time <| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|remove> <amount> (-s\|-f\|-sf\|-fs)` | - | `donutsmpcore.time.set` | Move the world's time forward or back |
| `/noon` `/midnight` `/day` `/dawn` `/morning` `/sundown` `/dusk` `(-s\|-f\|-sf\|-fs)` | - | `donutsmpcore.time.| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |` | `/time set` that time |
| `/gmc (player)` | - | `donutsmpcore.staff.gamemode` | Creative mode |
| `/gms (player)` | - | `donutsmpcore.staff.gamemode` | Survival mode |
| `/gma (player)` | - | `donutsmpcore.staff.gamemode` | Adventure mode |
| `/gmsp (player)` | - | `donutsmpcore.staff.gamemode` | Spectator mode |
| `/tp <target> (player) \| /tp <x> <y> <z> (yaw) (pitch)` | - | `donutsmpcore.staff.tp` | Teleport to a player or coordinates |
| `/tpo <target> (player)` | - | `donutsmpcore.staff.tp` | Teleport to a player or coordinates |
| `/tphere <player>` | - | `donutsmpcore.staff.tphere` | Teleport a player to you |
| `/tpohere <player>` | - | `donutsmpcore.staff.tphere` | Teleport a player to you |
| `/tppos (player) <x> <y> <z> (yaw) (pitch)` | - | `donutsmpcore.staff.tppos` | Teleport to coordinates |
| `/tpopos (player) <x> <y> <z> (yaw) (pitch)` | - | `donutsmpcore.staff.tppos` | Teleport to coordinates |
| `/jump` | - | `donutsmpcore.staff.jump` | Teleport onto the block you are looking at |
| `/top` | - | `donutsmpcore.staff.top` | Teleport to the highest block above you |
| `/down` | - | `donutsmpcore.staff.down` | Teleport down one floor |
| `/upper` | up | `donutsmpcore.staff.upper` | Teleport up one floor |
| `/i <item> (amount) (player)` | - | `donutsmpcore.staff.item` | Give items |
| `/hat (player)` | - | `donutsmpcore.staff.hat` | Wear the held item, or a player's head |
| `/head (player)` | skull | `donutsmpcore.staff.head` | Get a player's head |
| `/freeze <player>` | - | `donutsmpcore.staff.freeze` | Freeze or unfreeze a player |
| `/sudo <player> <command...> \| /sudo <player> c:<message>` | - | `donutsmpcore.staff.sudo` | Make a player run a command or chat |
| `/broadcast <message>` | bc, bcast | `donutsmpcore.staff.broadcast` | Broadcast a message |
| `/near (distance)` | - | `donutsmpcore.staff.near` | List nearby players |
| `/findplayer <player>` | fp, locate, locateplayer | `donutsmpcore.staff.findplayer` | Find where a player is |
| `/kill <player>` | - | `donutsmpcore.kill` | Kill a player (after confirming) |
| `/wipe <player>` | - | `donutsmpcore.admin.wipe` | Re| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | a player's data |
| `/invsee <player>` | inv, cinv, oi | `donutsmpcore.staff.invsee` | View and edit a player's inventory |
| `/donutinvs restore <player>` | - | `donutinvs.restore` | Restore inventory backups |
| `/offend <player> <reason> (time)` | - | `donutpunishments.offend` | Ban a player |
| `/unban <player\|banid>` | unoffend | `donutpunishments.unban` | Lift a ban by player or ban id |
| `/seereports` | - | `donutsmpcore.seereports` | View open player reports |
| `/opendonut <reload\|version>` | opendonut, dsc | `donutcore.admin` | OpenDonut admin |
| `/server| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |tings` | ssettings, livesettings | `donutsmpcore.serversettings` | Server settings and live feature toggles |
| `/maintenance <on (kick message)\|off\|status>` | - | `donutsmpcore.maintenance` | Turn maintenance mode on or off |
| `/maintenance users <| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|remove> <player-name\|player-uuid>` | - | `donutsmpcore.maintenance` | Edit the maintenance allow list |
| `/streamer <| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |\|remove\|list> (player)` | streamers | `donutcc.live.streamer` | Manage registered streamers |
| `/aliaseditor (list (page)\|info <alias>\|add <alias> <line>\|set <alias> <line#> <line>\|remove <alias> (line#)\|toggle <alias>\|perm <alias> <node\|default\|none>\|tab <alias> <suggestions\|none>\|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |
| `/placeholders (<page>\|<search> (page))` | - | `opendonut.placeholders` | List every `%opendonut_*%` placeholder with your own value; click one to copy it |

## Permissions

Declared defaults (anything not listed defaults to operators). `donuthomes.<N>` grants N homes; the highest granted N up to 100 wins. `donuttags.tag.<id>` and `donuttags.group.<group>` unlock chat tags. `donutlobby.doublejump.max.<N>` | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |s double jumps per air time. `donutitems.rename.color.<name>` / `donutitems.rename.style.<name>` unlock rename formatting; `donutitems.enchant.<name>` set to false blocks one enchantment.

| Permission | Default | Description |
|---|---|---|
| `donutcore.admin` | op | OpenDonut admin commands |
| `donutrtp.use` | true | Use /rtp |
| `donutsmpcore.rtp.bypass-cooldown` | op | Skip the /rtp cooldown |
| `donutsmpcore.respawnrtp.bypass` | false | Respawn normally instead of being sent to a random location |
| `donutsmpcore.teleport.bypass-warmup` | op | Teleport without the stand-still countdown |
| `donutsmpcore.combat.bypass` | false | Ignore combat tag command and teleport blocks, and log out safely |
| `donutsmpcore.afk` | true | Use /afk |
| `donutsmpcore.playtime` | true | Use /playtime and /playtimetop |
| `donutsmpcore.playtime.others` | true | View another player's playtime |
| `donutsmpcore.stats.others` | true | View another player's /stats |
| `donutsmpcore.profile.homes` | op | See another player's home locations on their /profile |
| `donutsmpcore.enderchest.use` | true | Open your ender chest with /ec |
| `donutsmpcore.enderchest.others` | op | View another player's ender chest |
| `donutsmpcore.enderchest.edit` | op | Edit another player's ender chest, including while they are offline |
| `donutsmpcore.repair.use` | true | Repair the held item |
| `donutsmpcore.repair.all` | false | Repair everything in your inventory |
| `donutsmpcore.repair.others` | false | Repair another player's items |
| `donutsmpcore.trash.use` | false | Use /trashcan |
| `donutsmpcore.workbench` | true | Open virtual workstations |
| `donutsmpcore.nv` | op | Toggle night vision |
| `donutsmpcore.recipes` | true | Browse recipes |
| `donutsmpcore.recipes.refresh` | op | Re-read the recipe list |
| `donutsmpcore.chat.color` | op | Use colour codes in chat and private messages |
| `donutsmpcore.msg.bypass` | op | Message players who turned private messages off |
| `donutsmpcore.msg.spy` | false | See every private message |
| `donutsmpcore.nick.use` | false | Set your own nickname |
| `donutsmpcore.nick.others` | false | Set another player's nickname |
| `donutsmpcore.nick.color` | false | Use colour codes in nicknames |
| `donutsmpcore.shards.admin` | op | Give, take and | `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor | shards |
| `donutcredits.use` | true | View credits and open /creditshop |
| `donutcredits.pay` | true | Pay and request credits |
| `donutcredits.gift` | true | Gift ranks and chat tags to other players with /gift |
| `donutcredits.admin` | false | Manage credits and the credits shop |
| `donuttags.admin` | false | Manage chat tags |
| `donutback.use.back` | true | Use /back |
| `donutback.use.death` | true | Use /dback |
| `donutback.others` | op | Use another player's back locations |
| `donutback.teleportothers` | op | Send another player to a back location |
| `donuthomes.cmi` | false | View and import legacy CMI homes (`/cmihomes`, `/donuthomes`) |
| `donuthomes.unlimited` | false | Unlimited homes |
| `donuthomes.1` | true | Allow 1 home |
| `donuthomes.2` | false | Allow 2 homes |
| `donuthomes.3` | false | Allow 3 homes |
| `donuthomes.4` | false | Allow 4 homes |
| `donuthomes.5` | false | Allow 5 homes |
| `donuthomes.10` | false | Allow 10 homes |
| `donuthomes.25` | false | Allow 25 homes |
| `donuthomes.50` | false | Allow 50 homes |
| `donuthomes.100` | false | Allow 100 homes |
| `donutlobby.doublejump.max.1` | true | One double jump per air time where double jump is allowed |
| `donutitems.rename` | true | Rename the held item |
| `donutitems.rename.color.hex` | false | Use hex colours in /rename |
| `donutitems.enchant` | op | Enchant the held item |
| `donutitems.enchant.unsafe` | false | Enchant above vanilla levels or onto items that do not fit |
| `donutsmpcore.staff.others` | false | Use staff commands on other players |
| `donutsmpcore.staff.invsee.edit` | false | Edit inventories opened with /invsee |
| `donutsmpcore.staff.invsee.preventmodify` | false | Stop other staff editing your inventory through /invsee |
| `donutsmpcore.staff.invsee.location` | false | See and teleport to a player's location from /invsee |
| `donutsmpcore.staff.findplayer` | op | Use /findplayer |
| `donutsmpcore.seereports` | op | See and manage player reports |
| `donutpunishments.offend` | op | Ban players |
| `donutpunishments.unban` | op | Unban players |
| `donutinvs.restore` | false | Restore inventory backups |
| `donutsmpcore.server| `/aliaseditor (list (page)|info <alias>|add <alias> <line>|set <alias> <line#> <line>|remove <alias> (line#)|toggle <alias>|perm <alias> <node|default|none>|tab <alias> <suggestions|none>|reload)` | - | `donutalias.admin` | Manage custom command aliases; with no arguments, opens a clickable chat editor |tings` | op | Change server settings and toggle features live with /serversettings |
| `donutsmpcore.ffa.admin` | op | Manage FFA spawns and regions with /ffa |
| `donutsmpcore.maintenance` | op | Use /maintenance |
| `donutsmpcore.maintenance.bypass` | op | Not kicked when maintenance mode is turned on |
| `donutcc.live.go-live` | false | Announce yourself as live |
| `donutcc.live.go-live.others` | op | Announce another streamer as live |
| `donutcc.live.streamer` | op | Manage streamers |
| `donutalias.admin` | false | Manage aliases |


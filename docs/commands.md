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
| `/shards (<target> (get\|<add\|set\|remove> <amount>))` | - | `opencore.commands.shards.admin` for add/set/remove | View shards, or manage a player's shards |
| `/credits (<target> (get\|<add\|set\|remove> <amount>)\|pay <player> <amount>\|ask <player> <amount>\|accept\|deny)` | credit | `opencore.commands.credits.admin` for add/set/remove | View, send or request credits, or manage a player's credits |
| `/healplate` | - | - | Recharge the healplate armor you are wearing with shards |
| `/charges` | - | - | Recharge the bore and woodchopper tools in your inventory with shards |
| `/gems (<target> (get\|<add\|set\|remove> <amount>))` | `gem` | `opencore.commands.gems.admin` for add/set/remove | View gems, or manage a player's gems |
| `/votecredits (<target> (get\|<add\|set\|remove> <amount>))` | - | `opencore.commands.votecredits.admin` for add/set/remove | View vote credits, or manage a player's vote credits |
| `/vote` | - | `opencore.commands.vote.default` | Open the vote menu, which sends the voting link |
| `/voteparty` | - | `opencore.commands.voteparty.default` | See how many votes the next vote party needs |
| `/votepartyadmin <set\|add\|remove> <count>` | - | `opencore.commands.votepartyadmin.default` | Set, add to or remove from the votes counted towards the next vote party |
| `/voteadmin <player> (<set\|add\|remove> <count>\|wipe)` | - | `opencore.commands.voteadmin.default` | Set, add to, remove from or erase a player's votes |
| `/creditshop` | - | - | Open the credits shop |
| `/gift <player>` | - | `opencore.commands.gift.default` | Gift a rank or chat tag to another player with credits |
| `/tags` | - | - | Choose your chat tag |
| `/homes (player)` | - | - | Open your homes menu, or another player's homes (`opencore.commands.homes.others`) |
| `/home <home>` | - | - | Teleport to one of your homes by number or name |
| `/homeother <player> <home>` | - | `opencore.commands.homeother.default` | Teleport to another player's home by number or name |
| `/sethome (name)` | - | - | Save a home in the next free slot, optionally with a name |
| `/delhome <number\|name>` | - | - | Delete a home by number or name |
| `/spawn (spawn-id)` | - | - | Teleport to the main spawn, or to a spawn by id |
| `/spawns` | - | - | Open the spawn menu |
| `/mainspawn` | - | - | Teleport to the main spawn |
| `/warp (name)` | warps | - | Warp to a preset location |
| `/ffa` | - | - | Teleport to a random FFA arena spawn |
| `/order (create (<amount> <price each> (item))\|mine)` | `/orders` | - | Browse buy orders, post one (held item if none named), or manage your own |
| `/back (<player> (target)\|<n> <player> (target))` | - | `opencore.commands.back.default` | Return to a previous location |
| `/dback (<player> (target))` | - | `opencore.commands.dback.default` | Return to your last death location |
| `/tpa <player>` | - | - | Ask to teleport to a player |
| `/tpahere <player>` | - | - | Ask a player to teleport to you |
| `/tpaccept (player)` | - | - | Accept a teleport request |
| `/tpdeny (player)` | - | - | Deny a teleport request |
| `/tpacancel (player)` | - | - | Cancel your outgoing teleport requests |
| `/tpauto` | - | - | Toggle accepting teleport requests automatically |
| `/rtp (<world> (quadrant))` | - | `opencore.commands.rtp.default` | Random teleport to a quadrant of a world |
| `/team (subcommand)` | t, teams | - | Team menu and management |
| `/msg <player> <message>` | tell, w, whisper, pm, dm | - | Send a private message |
| `/reply <message>` | r | - | Reply to your last private message |
| `/afk` | - | `opencore.commands.afk.default` | Toggle AFK |
| `/stats (player)` | statistics, stat | - | View player statistics |
| `/lastonline (-chat)` | - | `opencore.commands.lastonline.default` | List online players by session playtime, then who logged off most recently (`-chat` prints the top 10 to chat) |
| `/leaderboards (board)` | - | - | Open the leaderboards |
| `/leaderboard (spawn\|remove\|refresh\|info\|holotp)` | - | - | Open the leaderboards, or manage leaderboard holograms (admin) |
| `/slayer ((player)\|open <mob>\|collect <<category>\|all>)` | slayers | `opencore.commands.slayer.default` | Open the slayer menu, or claim every completed level's karma in a category or everywhere (`collect`, alias `claim`) |
| `/profile (player)` | playerprofile | - | View a player's profile |
| `/playtime (player)` | pt, playtimes | `opencore.commands.playtime.default` | View playtime |
| `/playtimetop` | pttop, topplaytime, playtimelb | `opencore.commands.playtimetop.default` | The playtime leaderboard |
| `/enderchest (player)` | ec, ender | `opencore.commands.enderchest.default` | Open your ender chest (or another player's) |
| `/reports <player> <reason>` | report | - | Report a player to staff |
| `/repair (hand\|all) (player)` | - | `opencore.commands.repair.default` | Repair the held item, or everything |
| `/compact` | condense | `opencore.commands.compact.default` | Turn every nine nuggets, ingots, gems and similar plain items in your inventory into their block form |
| `/uncompact` | uncondense | `opencore.commands.uncompact.default` | Turn the held blocks (or ingots) back into items, as many as fit |
| `/rename <name> \| /rename clear` | itemname, renameitem | `opencore.commands.rename.default` | Rename the held item |
| `/enchant <enchantment> (level\|remove)` | enchantment, enchantitem | `opencore.commands.enchant.default` | Enchant the held item (also takes the custom enchants `veinmining` and `replanting`) |
| `/trashcan` | trash | `opencore.commands.trashcan.default` | Throw items away |
| `/workbench <type>` | workbenches | `opencore.commands.workbench.default` | Open a virtual workstation |
| `/craft` | - | `opencore.commands.craft.default` | Open a crafting table |
| `/anvil` | - | `opencore.commands.anvil.default` | Open an anvil |
| `/stonecutter` | - | `opencore.commands.stonecutter.default` | Open a stonecutter |
| `/smith` | smithing | `opencore.commands.smith.default` | Open a smithing table |
| `/grindstone` | - | `opencore.commands.grindstone.default` | Open a grindstone |
| `/loom` | - | `opencore.commands.loom.default` | Open a loom |
| `/cartography` | - | `opencore.commands.cartography.default` | Open a cartography table |
| `/enchanting` | etable | `opencore.commands.enchanting.default` | Open an enchanting table |
| `/nv` | nightvision | `opencore.commands.nv.default` | Toggle night vision |
| `/ping (player)` | - | - | Check your ping or another player's |
| `/pling (player) (volume) (pitch)` | - | `opencore.commands.pling.default` | Play an alert sound for yourself or another player |
| `/time get (days\|12hr\|24hr\|ticks\|full)` | - | `opencore.commands.time.default` | Show the world's time |
| `/discord` | dc | - | Show the Discord link |
| `/transferpet <player> (-force)` | - | `opencore.commands.transferpet.default` | Give the pet you are looking at to another player |
| `/help` | - | - | Server information |
| `/rules` | - | - | Server rules |
| `/media` | - | - | Media rank information |
| `/guide` | - | - | Server guide |
| `/store` | - | - | Server store |
| `/recipes (workstation\|refresh)` | recipe | `opencore.commands.recipes.default` | Browse server recipes |
| `/imlive <link> (streamer)` | live, golive | - | Announce that you are live |
| `/nick <display> (player) \| /nick reset (player)` | - | `opencore.commands.nick.default` | Set a nickname |

## Staff & admin commands

| Command | Aliases | Permission | Description |
|---|---|---|---|
| `/eco <give\|take\|set\|reset> <player> (amount)` | economy | `opencore.commands.eco.default` | Economy admin |
| `/creditseditor` | - | `opencore.commands.creditseditor.default` | Edit the credits shop |
| `/tag <create\|set\|remove\|grant\|revoke\|list\|group> ...` | - | `opencore.commands.tag.default` | Manage chat tags |
| `/setspawn <location\|wand\|region\|max\|remove\|list> (spawn-id) (amount)` | - | `opencore.commands.setspawn.default` | Manage spawn points |
| `/customenchant <custom-enchantment> <get\|apply\|remove> (level)` | - | `opencore.commands.customenchant.default` | Get a custom enchant book, or apply/remove one on the held tool (level defaults to 1) |
| `/setcrate <vote\|gem\|shard> <crate-name>` | - | `opencore.commands.setcrate.default` | Make the next block you break or click a crate |
| `/delcrate` | - | `opencore.commands.delcrate.default` | Remove the crate at the next block you break or click |
| `/setmainspawn` | - | `opencore.commands.setmainspawn.default` | Set the main spawn to your location |
| `/mainspawnjoin` | - | `opencore.commands.mainspawnjoin.default` | Toggle sending players to the main spawn on every join |
| `/donutcorewand` | - | `opencore.commands.donutcorewand.default` | Get the selection wand |
| `/setwarp <name> (permission)` | - | `opencore.commands.setwarp.default` | Create or move a warp at your location |
| `/delwarp <name>` | - | `opencore.commands.delwarp.default` | Delete a warp |
| `/rtpzone <create <id> (destination)\|delete <id>\|list\|info\|reload\|wand>` | - | `opencore.commands.rtpzone.default` | Manage RTP zones |
| `/ffa <set <id>\|remove <id>\|add\|go <id>\|list>` | - | `opencore.commands.ffa.admin` | Manage FFA spawns (ids start at 1; `set` past the end appends, `remove` moves later spawns down) |
| `/ffa region <wand\|pos1 (region-id)\|pos2 (region-id)>` | - | `opencore.commands.ffa.admin` | Get the selection wand or set a selection corner at your feet (with a region id, move that region's corner) |
| `/ffa region <create\|redefine\|delete\|select\|info> <region-id>` / `/ffa region list` | - | `opencore.commands.ffa.admin` | Manage FFA regions; `select` makes the region your WorldEdit and wand selection |
| `/ffa region edit <region-id> setting <setting> <value>` | - | `opencore.commands.ffa.admin` | Change an FFA region setting |
| `/ffa region set-void-y <void-y>` | - | `opencore.commands.ffa.admin` | Players at or below this y in or under any FFA region die instantly; `unset` turns it off |
| `/cmihomes (player) \| /cmihomes import <player\|all>` | - | `opencore.commands.cmihomes.default` | View or import homes from a legacy CMI database |
| `/donuthomes import cmi (<player>\|all)` | - | `opencore.commands.donuthomes.default` | Import every player's CMI homes, or one player's |
| `/heal (player)` | - | `opencore.commands.heal.default` | Heal yourself or another player |
| `/feed (player)` | - | `opencore.commands.feed.default` | Feed yourself or another player |
| `/extinguish (player)` | - | `opencore.commands.extinguish.default` | Extinguish yourself or another player |
| `/air (player)` | - | `opencore.commands.air.default` | Restore air for yourself or another player |
| `/fly ((true\|false)\|<player> (true\|false))` | - | `opencore.commands.fly.default` | Toggle flight, or set it with `true`/`false`. Toggles from whether the player may fly right now |
| `/flyspeed <1-10> (player)` | - | `opencore.commands.flyspeed.default` | Set fly speed (1-10) |
| `/god (player)` | - | `opencore.commands.god.default` | Toggle god mode (mobs also stop targeting the player) |
| `/notarget (target)` | - | `opencore.commands.notarget.default` | Toggle whether mobs target the player |
| `/time set <time> (-s\|-f\|-sf\|-fs)` | - | `opencore.commands.time.set` | Change the world's time, smoothly by default (see Time in features) |
| `/time <add\|remove> <amount> (-s\|-f\|-sf\|-fs)` | - | `opencore.commands.time.set` | Move the world's time forward or back |
| `/noon` `/midnight` `/day` `/dawn` `/morning` `/sundown` `/dusk` `(-s\|-f\|-sf\|-fs)` | - | `opencore.commands.<command>.default` (e.g. `opencore.commands.noon.default`) | `/time set` that time |
| `/gmc (player)` | - | `opencore.commands.gmc.default` | Creative mode |
| `/gms (player)` | - | `opencore.commands.gms.default` | Survival mode |
| `/gma (player)` | - | `opencore.commands.gma.default` | Adventure mode |
| `/gmsp (player)` | - | `opencore.commands.gmsp.default` | Spectator mode |
| `/tp <target> (player) \| /tp <x> <y> <z> (yaw) (pitch)` | - | `opencore.commands.tp.default` | Teleport to a player or coordinates |
| `/tpo <target> (player)` | - | `opencore.commands.tpo.default` | Teleport to a player or coordinates |
| `/tphere <player>` | - | `opencore.commands.tphere.default` | Teleport a player to you |
| `/tpohere <player>` | - | `opencore.commands.tpohere.default` | Teleport a player to you |
| `/tppos (player) <x> <y> <z> (yaw) (pitch)` | - | `opencore.commands.tppos.default` | Teleport to coordinates |
| `/tpopos (player) <x> <y> <z> (yaw) (pitch)` | - | `opencore.commands.tpopos.default` | Teleport to coordinates |
| `/jump` | - | `opencore.commands.jump.default` | Teleport onto the block you are looking at |
| `/top` | - | `opencore.commands.top.default` | Teleport to the highest block above you |
| `/down` | - | `opencore.commands.down.default` | Teleport down one floor |
| `/upper` | up | `opencore.commands.upper.default` | Teleport up one floor |
| `/i <item> (amount) (player)` | - | `opencore.commands.i.default` | Give items, modded ones included (`create:wrench`) |
| `/give <player> <item> (amount)` | - | `opencore.commands.give.default` | Give a player items, modded ones included; selectors and item data go to `/minecraft:give` |
| `/hat (player)` | - | `opencore.commands.hat.default` | Wear the held item, or a player's head |
| `/head (player)` | skull | `opencore.commands.head.default` | Get a player's head |
| `/freeze <player>` | - | `opencore.commands.freeze.default` | Freeze or unfreeze a player |
| `/sudo <player> <command...> \| /sudo <player> c:<message>` | - | `opencore.commands.sudo.default` | Make a player run a command or chat |
| `/broadcast <message>` | bc, bcast | `opencore.commands.broadcast.default` | Broadcast a message |
| `/near (distance)` | - | `opencore.commands.near.default` | List nearby players |
| `/findplayer <player>` | fp, locate, locateplayer | `opencore.commands.findplayer.default` | Find where a player is |
| `/kill <player>` | - | `opencore.commands.kill.default` | Kill a player (after confirming) |
| `/wipe <player>` | - | `opencore.commands.wipe.default` | Reset a player's data |
| `/invsee <player>` | inv, cinv, oi | `opencore.commands.invsee.default` | View and edit a player's inventory |
| `/donutinvs restore <player>` | - | `opencore.commands.donutinvs.default` | Restore inventory backups |
| `/offend <player> <reason> (time)` | - | `opencore.commands.offend.default` | Ban a player |
| `/unban <player\|banid>` | unoffend | `opencore.commands.unban.default` | Lift a ban by player or ban id |
| `/seereports` | - | `opencore.commands.seereports.default` | View open player reports |
| `/opencore <reload\|version>` | opencore, dsc | `opencore.commands.reload.default` / `opencore.commands.version.default` | OpenCore admin |
| `/opencore admin permissions list (<page>)` | opencore, dsc | `opencore.commands.admin.permissions.default` and `opencore.commands.admin.permissions.list` | List every declared OpenCore permission with its default, a page at a time; click one to copy it |
| `/opencore admin permissions gui <luckperms-group\|luckperms-player>` | opencore, dsc | `opencore.commands.admin.permissions.default` and `opencore.commands.admin.permissions.gui` | Needs LuckPerms. Opens a menu to set any OpenCore permission on a group (checked first) or player: left-click sets true or false, right-click unsets |
| `/serversettings` | ssettings, livesettings | `opencore.commands.serversettings.default` | Server settings and live feature toggles |
| `/maintenance <on (kick message)\|off\|status>` | - | `opencore.commands.maintenance.default` | Turn maintenance mode on or off |
| `/maintenance users <add\|remove> <player-name\|player-uuid>` | - | `opencore.commands.maintenance.default` | Edit the maintenance allow list |
| `/streamer <add\|remove\|list> (player)` | streamers | `opencore.commands.streamer.default` | Manage registered streamers |
| `/aliaseditor (list (page)\|info <alias>\|add <alias> <line>\|set <alias> <line#> <line>\|remove <alias> (line#)\|toggle <alias>\|perm <alias> <node\|default\|none>\|tab <alias> <suggestions\|none>\|reload)` | - | `opencore.commands.aliaseditor.default` | Manage custom command aliases; with no arguments, opens a clickable chat editor |
| `/customgui <list\|reload\|create <gui>\|open <gui> (player)>` | customguis, cgui | `opencore.commands.customgui.default` | Create, reload and open your own menus from `custom-guis/` |
| `/placeholders (<page>\|<search> (page))` | - | `opencore.commands.placeholders.default` | List every `%opencore_*%` placeholder with your own value; click one to copy it |

## Permissions

Every node starts with `opencore.`, named as `agent-docs/permission-docs.md` lays out:
`opencore.<feature>.<sub-feature>` for features and `opencore.commands.<command>.<sub-feature>`
for commands, where `opencore.commands.<command>.default` is plain use of the command. The
subcommands of `/opencore` count as commands, so `/opencore admin permissions list` needs
`opencore.commands.admin.permissions.default` and `opencore.commands.admin.permissions.list`.

Every earlier name of a node still works, so existing LuckPerms groups need no changes:

| Former node | Now |
|---|---|
| `opencore.rtp.use`, `opencore.staff.heal`, `opencore.admin`, ... | `opencore.commands.rtp.default`, `opencore.commands.heal.default`, `opencore.commands.eco.default`, ... |
| `opencore.items.enchant.<rest>`, `opencore.items.rename.color.<rest>`, `opencore.items.rename.style.<rest>`, `opencore.staff.invsee.<rest>` | `opencore.commands.enchant.<rest>`, `opencore.commands.rename.color.<rest>`, `opencore.commands.rename.style.<rest>`, `opencore.commands.invsee.<rest>` |
| `donutsmpcore.<rest>`, `donutcore.<rest>`, `opendonut.<rest>` | `opencore.<rest>`, then renamed as above |
| `donuthomes.<rest>`, `donutrtp.<rest>`, `donutback.<rest>`, ... | `opencore.homes.<rest>`, `opencore.rtp.<rest>`, `opencore.back.<rest>`, ..., then renamed as above |

An earlier `opencore.` name shared by several commands counts for each of them:
`opencore.workbench` still opens all nine workstations, `opencore.staff.gamemode` all four
game mode commands, `opencore.time.set` `/time set` and the time shortcuts, and `opencore.admin`
every command it used to cover. The full list is `RENAMED` in
`common/src/main/java/gg/drak/opencore/util/PermissionHelper.java`.

The `donut*` row covers `donutalias`, `donutback`, `donutcc`, `donutcredits`, `donuthomes`,
`donutinvs`, `donutitems`, `donutlobby`, `donutpunishments`, `donutrtp` and `donuttags`.
Wildcards such as `donutsmpcore.*` work too, and so do denials: a negated `opencore.rtp.use`
or `donutrtp.use` still blocks `/rtp` even though `opencore.commands.rtp.default` defaults to
true. Otherwise a node set under its current name wins over a former name. A former name counts
only when it is granted or denied, so operators do not pick up `default: false` nodes through it.

Declared defaults (anything not listed defaults to operators). `opencore.homes.<N>` grants N homes; the highest granted N up to 100 wins. `opencore.tags.tag.<id>` and `opencore.tags.group.<group>` unlock chat tags. `opencore.lobby.doublejump.max.<N>` sets double jumps per air time. `opencore.commands.rename.color.<name>` / `opencore.commands.rename.style.<name>` unlock rename formatting; `opencore.commands.enchant.<name>` set to false blocks one enchantment. `opencore.alias.use.<alias>` runs an alias whose permission is `default`.

| Permission | Default | Description |
|---|---|---|
| `opencore.commands.placeholders.default` | op | Use /placeholders |
| `opencore.commands.time.default` | true | See the world's time with /time get |
| `opencore.commands.time.set` | op | Change the world's time with /time set|add|remove |
| `opencore.commands.noon.default` | op | Use /noon |
| `opencore.commands.midnight.default` | op | Use /midnight |
| `opencore.commands.day.default` | op | Use /day |
| `opencore.commands.dawn.default` | op | Use /dawn |
| `opencore.commands.morning.default` | op | Use /morning |
| `opencore.commands.sundown.default` | op | Use /sundown |
| `opencore.commands.dusk.default` | op | Use /dusk |
| `opencore.commands.eco.default` | false | Use /eco |
| `opencore.commands.setspawn.default` | false | Use /setspawn |
| `opencore.commands.setmainspawn.default` | false | Use /setmainspawn |
| `opencore.commands.mainspawnjoin.default` | false | Use /mainspawnjoin |
| `opencore.commands.donutcorewand.default` | false | Use /donutcorewand |
| `opencore.commands.setwarp.default` | false | Use /setwarp |
| `opencore.commands.delwarp.default` | false | Use /delwarp |
| `opencore.commands.rtpzone.default` | false | Use /rtpzone |
| `opencore.commands.donutdb.default` | false | Use /donutdb |
| `opencore.commands.reload.default` | false | Reload OpenCore with /opencore reload |
| `opencore.commands.version.default` | false | See the OpenCore version with /opencore version |
| `opencore.commands.leaderboard.admin` | false | Spawn, remove and refresh leaderboard holograms with /leaderboard |
| `opencore.commands.admin.permissions.default` | false | Needed for /opencore admin permissions list and gui |
| `opencore.commands.admin.permissions.list` | false | List every OpenCore permission with /opencore admin permissions list (also needs opencore.commands.admin.permissions.default) |
| `opencore.commands.admin.permissions.gui` | false | Set OpenCore permissions on LuckPerms groups and players with /opencore admin permissions gui (also needs opencore.commands.admin.permissions.default) |
| `opencore.commands.rtp.default` | true | Use /rtp |
| `opencore.rtp.bypass-cooldown` | op | Skip the /rtp cooldown |
| `opencore.rtp.bypass-charges` | op | Use /rtp without spending RTP charges |
| `opencore.rtp.charges.max.<n>` | - | Set the player's max RTP charges to `<n>` (replaces `rtp.charges.default-max`) |
| `opencore.rtp.respawn.bypass` | false | Respawn normally instead of being sent to a random location |
| `opencore.teleport.bypass-warmup` | op | Teleport without the stand-still countdown |
| `opencore.combat.bypass` | false | Ignore combat tag command and teleport blocks, and log out safely |
| `opencore.commands.afk.default` | true | Use /afk |
| `opencore.commands.playtime.default` | true | Use /playtime |
| `opencore.commands.playtimetop.default` | true | Use /playtimetop |
| `opencore.commands.playtime.others` | true | View another player's playtime |
| `opencore.commands.stats.others` | true | View another player's /stats |
| `opencore.commands.lastonline.default` | true | See who is online and who logged off most recently with /lastonline |
| `opencore.commands.progressionadmin.default` | op | Sync players' progression with /progressionadmin |
| `opencore.commands.progression.admin` | op | Change players' progression XP with /progression exp set|add|remove |
| `opencore.commands.collections.default` | true | Open the collections menu |
| `opencore.commands.collections.others` | true | View another player's collections |
| `opencore.commands.collectionshop.default` | true | Open the collection shop |
| `opencore.commands.collectionsadmin.default` | op | Sync players' collections with /collectionsadmin |
| `opencore.commands.collectionpoints.admin` | op | Add, set and remove collection points |
| `opencore.commands.slayer.default` | true | Open the slayer menu |
| `opencore.commands.slayer.others` | true | View another player's slayer progress |
| `opencore.commands.slayeradmin.default` | op | Edit and sync players' slayer kills with /slayeradmin |
| `opencore.karma.admin` | op | Toggle auto wb/gg for other players, and add, set and remove karma |
| `opencore.commands.profile.homes` | op | See another player's home locations on their /profile |
| `opencore.commands.enderchest.default` | true | Open your ender chest with /ec |
| `opencore.commands.enderchest.others` | op | View another player's ender chest |
| `opencore.commands.enderchest.edit` | op | Edit another player's ender chest, including while they are offline |
| `opencore.commands.repair.default` | false | Repair the held item |
| `opencore.commands.repair.all` | false | Repair everything in your inventory |
| `opencore.commands.repair.others` | false | Repair another player's items |
| `opencore.commands.compact.default` | op | Use /compact |
| `opencore.commands.uncompact.default` | op | Use /uncompact |
| `opencore.commands.trashcan.default` | false | Use /trashcan |
| `opencore.commands.workbench.default` | true | Use /workbench |
| `opencore.commands.craft.default` | true | Use /craft |
| `opencore.commands.anvil.default` | true | Use /anvil |
| `opencore.commands.stonecutter.default` | true | Use /stonecutter |
| `opencore.commands.smith.default` | true | Use /smith |
| `opencore.commands.grindstone.default` | true | Use /grindstone |
| `opencore.commands.loom.default` | true | Use /loom |
| `opencore.commands.cartography.default` | true | Use /cartography |
| `opencore.commands.enchanting.default` | true | Use /enchanting |
| `opencore.commands.nv.default` | op | Toggle night vision |
| `opencore.commands.pling.default` | op | Use /pling on yourself |
| `opencore.commands.pling.others` | op | Use /pling on other players |
| `opencore.commands.transferpet.default` | true | Give your own pets to other players with /transferpet |
| `opencore.commands.transferpet.force` | op | Use /transferpet -force on any tamed animal |
| `opencore.commands.recipes.default` | true | Browse recipes |
| `opencore.commands.recipes.refresh` | op | Re-read the recipe list |
| `opencore.chat.color` | op | Use colour codes in chat and private messages |
| `opencore.chat.item` | true | Show your held item in chat by typing `[item]` |
| `opencore.msg.bypass` | op | Message players who turned private messages off |
| `opencore.msg.spy` | false | See every private message |
| `opencore.commands.nick.default` | false | Set your own nickname |
| `opencore.commands.nick.others` | false | Set another player's nickname |
| `opencore.commands.nick.color` | false | Use colour codes in nicknames |
| `opencore.commands.shards.admin` | op | Add, set and remove shards |
| `opencore.commands.customenchant.default` | op | Use /customenchant |
| `opencore.commands.setcrate.default` | op | Use /setcrate |
| `opencore.commands.delcrate.default` | op | Use /delcrate |
| `opencore.commands.gems.admin` | op | Add, set and remove gems |
| `opencore.commands.votecredits.admin` | op | Add, set and remove vote credits (the console has it, for vote plugin rewards) |
| `opencore.commands.vote.default` | true | Open the vote menu with /vote |
| `opencore.commands.voteparty.default` | true | See the vote party progress with /voteparty |
| `opencore.commands.votepartyadmin.default` | op | Change the vote party's vote count with /votepartyadmin |
| `opencore.commands.voteadmin.default` | op | Change or erase a player's votes with /voteadmin |
| `opencore.commands.credits.default` | true | View credits with /credits |
| `opencore.commands.creditshop.default` | true | Open the credits shop with /creditshop |
| `opencore.commands.credits.pay` | true | Pay and request credits |
| `opencore.commands.gift.default` | true | Gift ranks and chat tags to other players with /gift |
| `opencore.commands.creditseditor.default` | false | Edit the credits shop with /creditseditor |
| `opencore.commands.credits.admin` | false | Manage players' credits with /credits |
| `opencore.commands.tag.default` | false | Manage chat tags |
| `opencore.commands.back.default` | true | Use /back |
| `opencore.commands.dback.default` | true | Use /dback |
| `opencore.commands.back.others` | op | Use another player's back locations |
| `opencore.commands.back.others.teleport` | op | Send another player to a back location |
| `opencore.commands.cmihomes.default` | false | Use /cmihomes |
| `opencore.commands.donuthomes.default` | false | Use /donuthomes |
| `opencore.commands.homeother.default` | op | Teleport to another player's homes with /homeother |
| `opencore.commands.homes.others` | op | View another player's homes with /homes <player> |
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
| `opencore.commands.rename.default` | false | Rename the held item |
| `opencore.commands.rename.color.hex` | false | Use hex colours in /rename |
| `opencore.commands.enchant.default` | false | Enchant the held item |
| `opencore.commands.enchant.unsafe` | false | Enchant above vanilla levels or onto items that do not fit |
| `opencore.staff.others` | false | Use staff commands on other players |
| `opencore.commands.invsee.edit` | false | Edit inventories opened with /invsee |
| `opencore.commands.invsee.preventmodify` | false | Stop other staff editing your inventory through /invsee |
| `opencore.commands.invsee.location` | false | See and teleport to a player's location from /invsee |
| `opencore.commands.findplayer.default` | op | Use /findplayer |
| `opencore.commands.seereports.default` | op | See and manage player reports with /seereports |
| `opencore.reports.bypass-cooldown` | op | Send reports without waiting between them |
| `opencore.reports.notify` | op | Get told about new player reports |
| `opencore.commands.offend.default` | op | Ban players |
| `opencore.commands.unban.default` | op | Unban players |
| `opencore.commands.donutinvs.default` | false | Restore inventory backups |
| `opencore.commands.serversettings.default` | op | Change server settings and toggle features live with /serversettings |
| `opencore.commands.ffa.admin` | op | Manage FFA spawns and regions with /ffa |
| `opencore.commands.maintenance.default` | op | Use /maintenance |
| `opencore.maintenance.bypass` | op | Not kicked when maintenance mode is turned on (joining still needs the allow list or operator status) |
| `opencore.commands.customgui.default` | op | Create, reload and open custom GUIs with /customgui |
| `opencore.custom-guis.<gui>` | op | Open a custom GUI whose `permission` is `default` |
| `opencore.commands.donutguis.default` | op | Reload and reset menu layouts with /donutguis |
| `opencore.commands.imlive.default` | false | Announce yourself as live |
| `opencore.commands.imlive.others` | op | Announce another streamer as live |
| `opencore.commands.streamer.default` | op | Manage streamers |
| `opencore.commands.aliaseditor.default` | false | Manage aliases |
| `opencore.commands.bounty.admin` | op | Remove bounties with /bounty remove |
| `opencore.commands.togglepvp.default` | true | Toggle your own PVP with /tpvp or /togglepvp |
| `opencore.commands.togglepvp.others` | op | Toggle another player's PVP |
| `opencore.commands.togglepvp.force` | op | Force-toggle PVP ignoring combat tag and cooldown |
| `opencore.commands.order.admin` | op | Cancel any player's order from the order menu (shift-right-click), refunding its owner |
| `opencore.orders.limit.<n>` | - | Set the player's order slots to `<n>` (replaces `orders.default-limit`) |
| `opencore.commands.community.admin` | op | Create, configure, start, finish, and cancel community goals |


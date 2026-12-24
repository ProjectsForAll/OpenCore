# Features

Every feature has a switch in `features.yml`, a tree where each feature holds an
`enabled` key and some hold sub-features with their own (`rtp` → `rtp.overworld`). A
sub-feature is on only while it and every feature above it are on. Small commands have
switches under `commands:` in `config.yml`. All of them can be flipped live in
`/serversettings`. Commands for a switched off feature reply with `general.command-disabled`.

```yaml
features:
  rtp:
    enabled: true
    nether:
      enabled: false
```

Servers that kept flat `features.<name>-enabled` keys in `config.yml` have them moved into
`features.yml` on startup.

## Currencies

- **Money** (`economy`, `economy.enabled`): with `economy.enabled: true` OpenCore
  stores balances and registers as the Vault economy. Set it to `false` if another plugin
  (Essentials, CMI...) owns the economy; `/bal`, `/pay` and the scoreboard then use that
  provider, and `/baltop` is unavailable. `/eco give|take|set|reset` for admins.
- **Shards** (`shards`): a whole-number second currency, earned by playtime spent
  not AFK (`shards.playtime-reward`: 1 every 10 minutes by default; partial time carries over
  between sessions). Same command shape as `/gems`, with add/set/remove needing
  `opencore.commands.shards.admin`.
- **Gems** (`gems`): earned by time spent AFK (`gems.afk-reward`: 1 every 10 minutes
  by default) and spent in gem crates. Cannot be paid to other players.
  `/gems (target)`, `/gems <target> get`, and `add|set|remove` with `opencore.commands.gems.admin`.
  Placeholders `%opencore_gems%` / `_raw`.
- **Vote credits** (`vote-credits`): spent in vote crates and paid for votes (see Voting).
  Another vote plugin can also run `votecredits %player% add 1`. Same command
  shape as `/gems`. Placeholders `%opencore_vote_credits%` / `_raw`.
- **Credits** (`credits`): admin-granted (web store) currency. `/credits pay|ask|accept|deny`,
  and the `/gems` shape for viewing and admin edits (`/credits <target> <add|set|remove> <amount>`). Spent in `/creditshop` on chat tags, ranks and command
  packages, which admins set up in `/creditseditor` (prices, commands, icons are typed in chat).
  A rank is a LuckPerms group with a tier: a player in that group, or in the group of a
  higher-tier rank, already owns it.
- **Gifting** (part of `credits`): `/gift <player>` buys a rank or chat tag from the
  credit shop for another online player, Hypixel-style, with a confirm screen before the
  credits are taken. Gifts are announced server-wide unless `credits.broadcast-gifts` is
  false. Each gift is logged (`credit_gifts` table); the sender's totals show in the `/gift`
  menu, the `/stats` menu (`gifts` item), and the placeholders `%opencore_gifts_total%`,
  `_ranks`, `_tags`, `%opencore_gifts_rank_<group>%` and `%opencore_gifts_tag_<tag-id>%`.

Players can refuse payments and hide payment alerts in `/settings`.

## Voting

Simple and essentials pay rewards for votes received by NuVotifier or a fork of it, such as
[azuvotifier](https://github.com/azurejelly/azuvotifier). Install one, set it up with your
voting sites, then list the rewards in `voting.yml`:

| Type | `value` | `count` |
|---|---|---|
| `COMMAND_PLAYER` | A command run as the player, with their permissions | Times it is run |
| `COMMAND_CONSOLE` | A command run from the console (`COMMAND` also works) | Times it is run |
| `ITEM` | An item, such as `DIAMOND` | Amount of the item |
| `EXP` | Not needed | Experience points |
| `VALUE` | `VOTE_TOKENS` (vote credits), `MONEY`, `SHARDS`, `GEMS` or `CREDITS` | Amount |

Each reward can set `require-online` (`true` when left out). With `true`, an offline voter gets
the reward when they next join. With `false`, the reward never waits for an offline voter:
`COMMAND_CONSOLE` runs as soon as the vote arrives, which suits broadcasts, and every other type
is dropped. A voter counts as offline when they are not on the server that received the vote.

`value` can use `%voter%`, `%service%`, `%server-name%`, `%current%` and `%needed%` (votes so
far towards the next vote party, and votes it needs), `%opencore_...%` and PlaceholderAPI
placeholders. Votes for players who are offline, dead or in a dungeon run are saved
(`pending_votes` table) and paid once the player can receive them. Votes whose username is not
a valid Minecraft name are ignored, since the name is used in console commands. If several
servers share one database, send each vote to only one of them, or it is paid more than once.

`/vote` opens a menu (`guis/votegui.yml`) whose sign sends the player the `link` from
`voting.yml` in chat. It works without a Votifier plugin; an empty `link` turns it off.
A `vote` alias in `aliases.yml` does not replace the command.

A vote party starts every `vote-party.count` votes (10 by default; 0 turns it off), counted
across all players and kept through restarts (`vote_party` table). `vote-party.rewards.all` goes
to everyone online on the server that received the vote, and `vote-party.rewards.last-voter` to
the player whose vote started the party. Both take the same reward types as `on-vote.rewards`,
with `%voter%` being the player receiving the reward, and are saved the same way for players
who cannot receive them yet. `/voteparty` shows the votes so far and the count needed.
`/votepartyadmin <set|add|remove> <count>` changes the votes so far, never below 0. It does not start
a party itself: if the count reaches what a party needs, the next vote starts it. A `voting.yml` without a `vote-party` section has no parties.

Every vote is added to the vote history (`vote_history` table) before its rewards run, so a
reward that uses these placeholders sees the vote that earned it:

| Placeholder | Value |
|---|---|
| `%opencore_voteparty_count_current%` | Votes counted towards the next party (0 while parties are off) |
| `%opencore_voteparty_count_needed%` | Votes a party needs (0 while parties are off) |
| `%opencore_voteparty_player_last_username%` | The latest voter |
| `%opencore_voteparty_player_ago_<n>_username%` | The voter `<n>` votes back; 1 is the latest, and a number past the oldest vote gives the oldest |
| `%opencore_voteparty_service_last%` | The voting site of the latest vote |
| `%opencore_voting_link%` | The `link` set in `voting.yml` |

The voter and site are empty until the first vote. Servers sharing a database pick up each
other's votes within about 10 seconds.

`/voteadmin <player> <set|add|remove> <count>` changes how many votes a player has in the vote
history, and `/voteadmin <player> wipe` erases them all. Removing takes the latest votes first, and
counts go up to 10,000. Erased votes no longer appear in the placeholders above; votes added this way
count towards the player's total but are not shown as the latest voter. Rewards, paid or still
waiting, and the vote party count do not change. The player does not need to have joined.

## Chat, names and tags

- **Chat** (`chat`): `chat.format` with `%prefix%` `%suffix%` (LuckPerms),
  `%displayname%`, `%tag%`/`%tag-left%`/`%tag-right%`, `%message%` and any PlaceholderAPI
  placeholder. Hovering the sender shows `chat.hover` from `messages.yml`; clicking starts
  a `/msg`. Player text is never parsed for colours unless they have
  `opencore.chat.color`. Turn the switch off to let another chat plugin format chat.
- **Item showcase** (`chat.item.enabled`, part of `chat`): typing `[item]` in chat
  shows the item in your main hand, with its name, enchantments, lore and durability on
  hover. Off by default in Simple and Lobby, on in Essentials. The placeholder and look are
  `chat.item.placeholder`, `chat.item.format` and `chat.item.amount-format`. Needs
  `opencore.chat.item` (everyone by default).
- **Chat pings** (`chat.ping.enabled`, part of `chat`): saying an online player's username
  or nickname in public chat shows it as `chat.ping.format` (`&a&o%name%`) and plays them
  `chat.ping.sound` (a flute note). Names match in any case, as whole words. Players who
  turned sound notifications off in `/settings` hear nothing; players hidden from the
  sender are neither highlighted nor pinged.
- **Display names**: `display-name.format` (prefix + nickname + suffix) is used for the
  display name, the tab list and join/quit messages (`connection-messages`). `/nick`.
- **Tags** (`tags`): `/tags` to pick one; `/tag` to create, group and grant them.
  Access is via grants, `opencore.tags.tag.<id>` or `opencore.tags.group.<group>`.
- **Private messages** (`msg`): `/msg`, `/r`. Staff with `opencore.msg.spy` see all.

## Teleports

All player teleports share a stand-still warmup (`tpa.teleport-countdown`); moving or taking
damage cancels it, `opencore.teleport.bypass-warmup` skips it, and the combat tag blocks it.

- **Homes** (`homes`): `/sethome (name)`, `/home <name|number>`, `/delhome`, and the
  `/homes` menu (beds teleport, dyes delete, shift-click renames, team home banner); staff with `opencore.commands.homes.others` can open `/homes <player>`, and with `opencore.commands.homeother.default` use `/homeother <player> <home>`.
  Limits come from `opencore.homes.<N>` / `opencore.homes.unlimited`. `/cmihomes` views legacy CMI
  homes; `/cmihomes import <player|all>` or `/donuthomes import cmi (<player>|all)` copies
  them into OpenCore, skipping home names a player already has.
- **TPA** (`tpa`): `/tpa`, `/tpahere`, `/tpaccept`, `/tpdeny`, `/tpacancel`, `/tpauto`.
  Players can turn off request types and the confirm menus in `/settings`.
- **Spawn** (`spawn`): `/spawn` goes to the main spawn (or opens the menu when
  none is set), `/spawn <id>` to a numbered spawn, and `/spawns` opens the menu. Admins set points with
  `/setspawn location <id>`, give them an area with the wand (`/donutcorewand`, then
  `/setspawn region <id>`) and a capacity (`/setspawn max`). First-join and respawn
  spawning are under `spawns:`. A separate main spawn is set with `/setmainspawn` and
  reached with `/mainspawn`; `/mainspawnjoin` opens a menu toggling whether every join
  (first joins included) lands there, which takes precedence over first-join spawning.
- **Warps** (`warps`): `/warp`, `/setwarp <name> (permission)`, `/delwarp`.
- **Back** (`back`): `/back` keeps the last `back.history-size` teleport origins;
  `/dback` returns to the last death. Both take other players with permissions.
- **RTP** (`rtp`, plus `rtp.overworld`/`nether`/`end`): destinations in
  `donutrtpconfig.yml`, each split at its center into four quadrants (`+x+z`, `+x-z`,
  `-x-z`, `-x+z`). `/rtp` picks a destination, then a quadrant; `/rtp <world> <quadrant>`
  goes straight there. Players who have been in that world before (and are not in it now)
  first choose between **Return to Last Location?** and **Continue to RTP**; returning has
  the usual warmup but no charge or cooldown, and lands on the closest safe spot. Safe spots are found with async chunk loading. First-join and
  respawn RTP are under `first-join-rtp` / `respawn-rtp` (respawns land instantly from a
  pool of pre-found spots); these, like RTP zones, use a random quadrant.
  Each `/rtp` spends an RTP charge (`rtp.charges`): players have `default-max` (1),
  or `<n>` with `opencore.rtp.charges.max.<n>`. The first charge spent starts a
  `refresh` timer (10m), after which all charges come back.
- **RTP zones** (`rtp.zone`, off when `rtp` is): select a box with the wand, `/rtpzone create <id>`;
  standing inside for `rtp-zone.countdown-seconds` sends the player to a random spot.

## Teams

`/team` (`teams`): create, invite, join, kick, promote/demote (managers can invite,
kick, set the home and toggle PvP), transfer, rename (colours only), team home, friendly
fire toggle, team chat (`/team chat` toggles, or `/team chat <message>`). Name colours on
the scoreboard follow `team-colors`. Other plugins can read teams through the API.

## Status, scoreboard and stats

- **Combat tag** (`combat`): see `combat:`. Blocks commands (except
  `allowed-commands`) and OpenCore teleports; logging out can kill the player.
- **AFK** (`afk`): `/afk`, auto-AFK after `afk.idle-seconds`, `[AFK]` in the tab list.
- **Scoreboard** (`scoreboard`): `scoreboard.lines` with `%opencore_*%` and
  PlaceholderAPI placeholders, built on Paper's own scoreboard API. Players can hide it.
  The default lines take their colours from `colors:` through `%opencore_colors_money%`,
  `_shards`, `_gems`, `_credits`, `_kills`, `_deaths`, `_playtime` and `_team`.
- **Stats** (`stats`): `/stats`. OpenCore counts blocks broken/placed, AFK time and
  FFA kills; kills, deaths, mob kills and playtime come from vanilla statistics.
  Kills in FFA regions count only as `ffa_kills`, never as `kills`.
  `/lastonline` lists online players the viewer can see as "Currently Online", longest
  current session first, then offline players by when they logged off, newest first, in a paged menu; `/lastonline -chat` prints the top 10 to chat, with `---` for slots nobody has filled.
- **Leaderboards** (`leaderboards`): `/leaderboards` (money, shards, gems, credits, kills, deaths,
  playtime, mob kills, blocks, FFA kills), holograms via `/leaderboard spawn <board>`, and LuckPerms
  group rewards in `leaderboards.yml` (`leaderboards.ranks`).
- **Profile / playtime**: `/profile`, `/playtime`, `/playtimetop`.

## Player utilities

`/settings`, `/enderchest` (54 slots with `enderchest`; the first 27 stay vanilla),
`/repair`, `/rename`, `/enchant`, `/compact`, `/uncompact`, `/trashcan`, `/craft` `/anvil` `/stonecutter` `/smith`
`/grindstone` `/loom` `/cartography` `/enchanting` and `/workbench <type>`
(`workbenches`), `/nv`, `/ping`, `/discord`, `/recipes` (click an item in a
recipe to see how it is made), and the YAML menus
`/help`, `/rules`, `/media`, `/guide`, `/store`.

Crates (`crates`, `crates.yml`): blocks that open a shop of rewards, each with its
own `price` in the crate type's currency: vote credits for vote crates, gems for gem crates
(Featured: 26.3 items such as poplar saplings, cushions and shelf mushrooms; Simple) and
shards for shard crates (Tool: Veinmining and Replanting books 10, Bore tools and Woodchopper axe 100; Armor:
Healplate pieces 100). A reward without a `price` costs `types.<TYPE>.price`. Rewards whose
item the server version lacks are skipped with a warning. Crate tokens are retired: tokens
still held are refunded at their old price (`tokens.<TYPE>.price`, 50 by default) on startup,
and `%opencore_gem_crate_tokens%` / `%opencore_shard_crate_tokens%` read 0. Each
reward's amount is rolled per player (between `count.min` and `count.max`), saved, and rolled
again for the whole crate after that player buys from it. Clicking a reward buys it; without
enough currency a villager "no" plays. The book in the middle of the top row explains this. Place a crate with
`/setcrate <vote|gem|shard> <crate-name>` then break or click a block (a crate can sit on many
blocks); `/delcrate` removes one the same way. Crate blocks cannot be broken, blown up or
pushed. Each nearby player sees their own hologram: the crate's name and their balance for
that crate's currency (`hologram.lines` in `crates.yml`).

Holograms (leaderboards, crates, RTP zones) are drawn by FancyHolograms when it is installed
(built against 2.10.0, runs on later 2.x such as 2.12.0) and by the server's own text displays
otherwise. `hologram-transparent-background` in `/serversettings` switches every hologram
between no background and the vanilla grey box, live.

Sharded items (`sharded-items`), handed out by the shard crates:
- **Veinmining book**: drag it onto an axe, pickaxe, shears, shovel or hoe in your inventory.
  Levels 1-10; each level grants 512 uses (crate rewards take a `level:`).
  Breaking a block mines the connected vein of the same block: logs with an axe (up to 128),
  ores with a pickaxe (64), leaves with shears (64), dirt/sand/gravel/clay with a shovel (16),
  grown crops with a hoe (25). Each veinmine uses one use, however many blocks it takes; the
  uses left show in the lore. Tools holding more uses than their level allows are capped.
- **Replanting book**: drag onto a hoe. Broken crops replant themselves using one dropped seed.
  Levels 1-10; each level grants 1000 uses, and each break uses one, even when a veinmine
  replants a whole field.
- Both enchants wear off when their uses run out.
- **Bore pickaxe / shovel**: netherite tools that break the 3x3x3 cube centred on the broken
  block, of any block type (not air, liquids or unbreakable blocks), with one explosion sound
  per break. A block the tool cannot harvest itself, such as stone under the shovel, drops what
  the right netherite tool would drop, with the bore's enchants. With veinmining on a bore,
  veins are followed from every block the bore broke. Each break uses one of 256 uses
  (`bore.uses`), shown as charges; at 0 it stays a bore but breaks only single blocks until
  recharged.
- **Woodchopper axe**: a netherite axe that fells the whole tree when you break a log: every
  connected log of the same type, up to `woodchopper.max-logs` (256). Each felled tree uses
  one of 256 uses (`woodchopper.uses`), shown as charges; at 0 it breaks single logs until recharged.
- `/charges` opens a menu of the bore and woodchopper tools in your inventory. Click one to
  recharge it to full, or recharge all of them at once. 1 shard buys 10 charges, rounded up
  per tool (`bore.charges-per-shard`, `woodchopper.charges-per-shard`).
- **Healplate helmet / chestplate / leggings / boots**: netherite armor. Taking damage gives
  Regeneration for 3 seconds with a 15 second cooldown: I with 1-2 pieces, II with 3, III with
  4, counting only pieces that still have charges. Each piece holds 100 charges and every
  regeneration spends one from each charged piece worn. `/healplate` opens a menu that recharges
  a worn piece to full, or every piece that needs it at once. 1 shard buys 10 charges, rounded
  up per piece, so a piece missing 99 charges costs 10 shards (all `healplate.*`
  in config.yml). Killed by a player while worn, each piece becomes plain netherite armor
  (enchants and name kept).

Admins can hand out books or change tools directly with
`/customenchant <veinmining|replanting> <get|apply|remove> (level)`, and `/enchant` accepts the
same two ids.

Extra blocks from veinmining, bore and woodchopper are broken as the player, so protection
plugins, fortune and silk touch apply to each. They cost no tool durability and no hunger or
saturation; only the block you broke yourself does.

Sharded items and custom-enchanted tools from older versions are updated to the current
name, lore and data when a player joins, opens a chest or other container, or picks one up.

Gameplay extras: the chainmail kit on respawn (`respawn-kit`, players can opt out),
bat phantom membrane drops, lobby double jump (`double-jump`; WorldGuard flag
`double-jump-allowed`), hiding other players and stopping monster spawns nearby (both in
`/settings`), and the anti health indicator (needs packetevents).

## Buy orders

- **Orders** (`orders`): `/order` lists every open order; `/order create (<amount>
  <price each> (item))` posts one for the named item, or for exactly the item in hand;
  `/order mine` shows your own. Posting takes amount x price at once. Other players deliver
  through a chest and are paid from that money; the owner collects the items from
  `/order mine`. Cancelling or expiring (`orders.expiration`) refunds what is left.
  Each player has `orders.default-limit` order slots (default 1), or `<n>` with
  `opencore.orders.limit.<n>` (the highest one held). An order keeps its slot until it
  has closed and all its delivered items have been collected.
  `opencore.commands.order.admin` cancels anyone's order (shift-right-click). Delivery alerts
  are the `order_notifications` setting in `/settings`.

## Collections (essentials)

Collection settings live in `collections.yml`; the `collections` switch is in
`features.yml`. Servers that kept them under `collections:` in `config.yml` have them moved over
on startup.

- **Collections** (`collections`): `/collections` tracks what each player gathers,
  with ten levels per collection. Claiming a level pays karma, experience points and
  collection points (`tier-rewards`). Shift right-click a category, a collection
  or the daily goals to claim everything completed there, or use
  `/collections collect <all|daily|<category>|<collection> (tier)>`.
- **Daily goals** (`daily`): `daily.count` goals (10 by default)
  drawn from `daily.pool` each day at midnight UTC, such as mining 250
  cobblestone or walking 1,000 blocks. A goal counts what its collection gains that day and
  pays `daily.rewards` once; unclaimed goals expire at midnight. Every server
  sharing a config draws the same goals.
- **Collection shop** (`/collectionshop`, or `/collections shop`; `shop`):
  collection points buy money (5 points = 1 by default) and the items in
  `shop.items`: bottles o' enchanting, sniffer eggs and armor trims priced by
  rarity (500, 1,000 or 2,000 points). Items whose material the server version lacks are left out.
  `/collectionpoints <target> <add|set|remove> <amount>` (`opencore.commands.collectionpoints.admin`)
  changes a player's points; `%opencore_collection_points%` shows them.

## Staff

- Strict OP (`strict-op:`): only players listed under `only-allow` (names or UUIDs) may be
  operators. Any other operator, online or offline, is de-opped on the tick after an `/op`
  command, when they join, and every `check-interval-seconds` (5 by default), and with `action: BAN` also banned through the server ban list.
  Online holders of `warn-staff.permission` are told who was caught.
- Self/other tools (`opencore.staff.others` for others): `/heal`, `/feed`, `/extinguish`,
  `/air`, `/fly`, `/flyspeed`, `/god`, `/notarget`, `/gmc` `/gms` `/gma` `/gmsp`. On an offline player the
  change is queued and applied at their next join. God, no-target, staff flight and freeze
  persist. Mobs never target a player in god mode or with `/notarget` on.
- Teleports: `/tp`, `/tphere`, `/tppos` (and `/tpo*`). An offline player is found where they
  logged out; moving an offline player queues it for their next join.
- `/invsee` (live for online players; the saved inventory, with edits applied at next join,
  for offline ones; CMI-style layout with armour, off hand, cursor, crafting grid, potion
  effects, info, location and an ender-chest button above the inventory), `/i`, `/give`, `/hat`, `/head`, `/freeze`, `/sudo`, `/broadcast`, `/near`,
  `/findplayer`, `/jump` `/top` `/down` `/upper`, `/kill` (confirm menu), `/wipe` (pick data
  to reset).
- **Bans** (`punishments`): `/offend <player> <reason> (time|perm)`, `/unban`;
  checked at login; optional Discord webhook.
- **Reports** (`reports`): `/reports`, `/seereports`.
- **Inventory backups** (`inventory-backup`, off by default): snapshots on join,
  leave, death and world change; `/donutinvs restore <player>` to preview, restore or copy.

## FFA arenas

`ffa`. `/ffa` sends a player to a random spawn from the list admins build with
`/ffa add`, `/ffa set <id>` and `/ffa remove <id>`. Regions are boxes made from the selection
wand (or a WorldEdit selection) with `/ffa region create <region-id>`, each with its own
settings (`/ffa region edit <region-id> setting <setting> <value>`):

| Setting | Values | Default | Effect |
|---|---|---|---|
| `item-durability` | true/false | false | false: items don't lose durability |
| `break-blocks`, `place-blocks` | allow/deny/unset | unset | Breaking and placing blocks (buckets included) |
| `item-drop`, `item-pickup` | allow/deny/unset | deny | Dropping and picking up items |
| `exp-drop`, `exp-pickup` | allow/deny/unset | unset | Experience orbs dropping on a player kill and being picked up |
| `elytra-flight` | allow/deny/unset | deny | Gliding with an elytra |
| `flyable-flight` | allow/deny/unset | unset | Creative-style flight in survival or adventure |
| `gamemode` | adventure/survival/creative/spectator/unset | adventure | The gamemode inside the region |

A player's gamemode and flight are saved on entering and given back on leaving (also on quit,
and on the next join after a crash). Players in creative or spectator are never switched, and
someone switched into either inside a region keeps it on leaving. Spawns, regions, settings,
the void-y and saved gamemodes are stored in the database.

Deaths in a region:

- **Player kill** — the victim drops their whole inventory. A death counts as a kill when a
  player dealt the killing damage (arrows and other projectiles included), or when the victim
  dies of fall damage while combat-tagged with another player, who gets the kill.
- **Anything else** — mobs, lava, fall damage out of combat, the void — the victim keeps
  their inventory and levels.
- Kills count toward `ffa_kills` (stat, placeholder, `/stats` and the `ffa_kills`
  leaderboard), not `kills`.

`/ffa region set-void-y <void-y>` sets one height for every region: a survival or adventure
player at or below it while in a region, anywhere in the column under one, or still falling
after being knocked out through a region's side, dies at once. A fall that started in a region
still counts as in that region until the player lands.
`/ffa region set-void-y unset` turns it off.

## OpenDungeons

With OpenDungeons installed (or its older builds, named DungeonQuest), OpenCore leaves dungeon
runs to it. A player counts as in a dungeon while they are in a run or spectating one and inside
OpenDungeons' dungeons world (playing, dead there, out of lives, or watching a run); a party
still waiting for its map to load is playing survival.

- God mode does not stop damage or hunger in a run, and mobs target players in god mode or
  with `/notarget` on like any other runner.
- Nobody flies in a run in survival or adventure, whichever plugin granted flight, and anyone flying
  when the run lets them in is grounded. Staff
  `/fly` is taken away on the way in and given back on the way out; `/fly` does nothing inside a run.
- Double jump, the chainmail respawn kit, respawn-to-spawn and respawn RTP are off
  (OpenDungeons decides where runners respawn).
- OpenCore teleports (homes, warps, spawn, TPA, RTP) refuse players in the dungeons world
  (`teleport.dungeon-blocked`) and destinations inside it. A warmup still running when a run
  starts is dropped. TPA requests to players in the dungeons world are refused
  (`tpa.target-in-dungeon`).
- /back never leads into the dungeons world: deaths there and teleports out of it are not recorded.
- In a run with a kit, inventory backups are not taken and the ender chest stays the vanilla
  one (OpenDungeons gives both back as they were afterwards), so kit items never reach survival.

## MythicMobs (essentials)

With MythicMobs installed, its mobs never count toward slayer's vanilla tracks: a MythicMobs
boss built on a zombie is not a zombie kill. `slayer.mythic-mobs.count-as-vanilla: true`
counts MythicMobs mobs without a track of their own as their vanilla mob again.

Tracks for MythicMobs mobs go under `slayer.mythic-mobs.tracks` in `config.yml`, keyed by track
id (letters, digits and `_`, not a vanilla mob's id):

```yaml
slayer:
  mythic-mobs:
    tracks:
      skeleton_king:
        mobs: [SkeletonKing, SkeletonKingEnraged]  # MythicMobs internal names
        name: "Skeleton King"                      # default: from the id
        icon: WITHER_SKELETON_SKULL                # default: SPAWNER
        category: bosses                           # default: mythic
        tiers: [1, 3, 5, 10, 25, 50, 100, 250, 500, 1000]
```

They work like any other track in `/slayer`, `/slayerlb`, `/slayeradmin` and level rewards,
including `/slayer collect mythic`.
The MythicMobs category only shows in the menus while it has tracks. Tracks reload with
`/opencore reload`. Vanilla stat sync (`slayer-sync-stats`) only touches vanilla tracks; note
that the vanilla `minecraft:killed` statistic counts MythicMobs kills as their base mob, so a
sync can still raise a vanilla track by those.

## Allow, deny and unset

Server settings and FFA region settings share these meanings: **deny** blocks the action,
**allow** permits it even when a plugin that ran earlier blocked it, and **unset** leaves it
to vanilla and other plugins.

## Time

`/time set <time>` moves the world to the next time the clock shows `<time>`, playing out
smoothly in the sky (whole days jump at once; the rest animates at `time.smooth.speed`).
`-s` skips straight there, `-f` sets the exact tick counted from day 0, and `-sf`/`-fs` do
both; `time.defaults` sets what happens without flags.

| `<time>` | Meaning |
|---|---|
| `dawn` `morning` `day` `noon` `sundown` `dusk` `midnight` | 5 AM, 6 AM, 7 AM, 12 PM, 6 PM, 7 PM, 12 AM (ticks 23000, 0, 1000, 6000, 12000, 13000, 18000) |
| `3PM`, `3:30pm`, `15:30` | A clock time |
| `<n>t` `<n>d` | Ticks, in-game days (24000 ticks) |
| `<n>s` `<n>m` `<n>h` | Real seconds, minutes, hours (20, 1200, 72000 ticks each) |
| `<n>S` `<n>M` `<n>H` | In-game seconds, minutes, hours (an in-game hour is 1000 ticks) |

`/noon`, `/midnight`, `/day`, `/dawn`, `/morning`, `/sundown` and `/dusk` run `/time set`
with that name and take the same flags. `/time add|remove <amount>` takes the same amounts. `/time get` shows the 12-hour time;
`days`, `24hr`, `ticks` and `full` show the rest. Placeholders, each formatted under
`time.placeholders` in `config.yml`: `%opencore_time_am%`, `_pm`, `_sign`, `_12hr_hours`,
`_12hr_minutes`, `_12hr_seconds`, `_12hr_formatted`, `_12hr_full`, the same for `24hr`, and
`_ticks`, `_daytime`, `_day`.

## Custom GUIs

Make your own menus in `custom-guis/`, one YAML file each, with their own commands,
permissions and buttons that run commands, charge money or open other menus. See
[Custom GUIs](configuration.md#custom-guis).

## Admin

`/opencore reload|version`, `/serversettings`, `/aliaseditor` (custom commands in
`aliases.yml`), `/imlive` and `/streamer` (`streaming`).

`/serversettings` opens a hub: **feature toggles** (every switch under `features:` and
`commands:` in `config.yml`) and **server settings**, stored in the database:

| Setting | Default | Effect |
|---|---|---|
| `allow-trample` | deny | Players and mobs trampling farmland |
| `wither-toggle` | unset | Building withers |
| `tnt-block-damage` / `tnt-entity-damage` | unset | TNT breaking blocks / hurting players and mobs |
| `crystal-block-damage` / `crystal-entity-damage` | unset | End crystals, likewise |
| `bed-block-damage` / `bed-entity-damage` | unset | Beds exploding in the Nether or End, likewise |
| `anchor-block-damage` / `anchor-entity-damage` | unset | Respawn anchors, likewise |
| `light-fire-near-players` | unset | Lighting fire within 2 blocks of another player |
| `whitelist` | the server's | The server whitelist (on/off) |
| `maintenance` | off | Maintenance mode (on/off) |
| `progression-sync-stats` | on | Essentials only: progression counts players' vanilla statistics (on/off) |
| `collections-sync-stats` | on | Essentials only: collections count players' vanilla statistics (on/off) |
| `slayer-sync-stats` | on | Essentials only: slayer counts players' vanilla kill statistics (on/off) |

With a sync setting on, amounts are raised to what the server's vanilla statistics hold
(on join, at each save, and for every player's stats file once, at the first start with it on), using the
`use-vanilla-stats` mapping (slayer reads `minecraft:killed`), so a sync never lowers anything.
`/collectionsadmin sync <all|<player>>`, `/slayeradmin sync <all|<player>>` and
`/progressionadmin sync <all|<player>>` run it on demand after a confirmation menu.

Denying only the block half of an explosion keeps its damage to players and mobs, and the
other way round; denying both stops the explosion.

**Maintenance** (`maintenance.yml`): `/maintenance on (kick message)` kicks everyone not on
`users.allow` (names or UUIDs; edit with `/maintenance users <add|remove> <player-name|player-uuid>`)
who lacks `opencore.maintenance.bypass`; until `/maintenance off`, only listed players and
operators can join. `message.kick` and `message.join` are the screens shown.

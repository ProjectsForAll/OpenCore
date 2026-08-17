# Player commands

Commands most players use day-to-day. Permissions listed are the primary gate; many default to `true` in `plugin.yml`.

## Economy & trading

| Command | Usage | Notes |
|---------|-------|-------|
| `/balance` | `/bal [player]` | Vault balance |
| `/pay` | `/pay <player> <amount>` | Transfer money |
| `/baltop` | `/baltop` | Richest players |
| `/shop` | `/shop` | Server shop |
| `/shardshop` | `/shardshop` | Shard store |
| `/shards` | `/shards [player]` | View shards |
| `/sell` | `/sell` | Quick-sell GUI |
| `/sellmulti` | `/sellmulti` | Multiplier upgrades |
| `/sellhistory` | `/sellhistory` | Past sales |
| `/worth` | `/worth` | Price browser |
| `/ah` | `/ah` | Auction house |
| `/order` | `/order` | Buy orders |
| `/credits` | `/credits …` | Credits balance / pay / ask |
| `/creditshop` | `/creditshop` | Credits shop |
| `/bounty` | `/bounty [add <player> <amount>] [player]` | View or place bounties |

## Teleportation

| Command | Usage | Notes |
|---------|-------|-------|
| `/rtp` | `/rtp` | Random teleport (`donutrtp.use`) |
| `/homes` | `/homes` or `/home <name>` | Homes GUI / teleport |
| `/sethome` | `/sethome [name]` | Next free slot |
| `/delhome` | `/delhome <number\|name>` | Remove home |
| `/tpa` | `/tpa <player>` | Request to teleport to them |
| `/tpahere` | `/tpahere <player>` | Request they come to you |
| `/tpaccept` | `/tpaccept [player]` | Accept request |
| `/tpauto` | `/tpauto` | Auto-accept toggle |
| `/tpacancel` | `/tpacancel [player]` | Cancel outgoing |
| `/spawn [spawn-id]` | `/spawn [spawn-id]` | Teleport to a spawn, or open the spawn menu without an ID |
| `/warp` | `/warp <destination>` | Preset warps |
| `/back` | `/back` | Previous location (`donutback.use.back`) |
| `/dback` | `/dback` | Death location (`donutback.use.death`) |
| `/afk` | `/afk` | AFK zones GUI |

Warmup for many teleports uses `tpa.teleport-countdown` (seconds). Set `0` for instant.

## Social & teams

| Command | Usage | Notes |
|---------|-------|-------|
| `/msg` | `/msg <player> <message>` | Private message |
| `/reply` | `/r <message>` | Reply |
| `/team` | `/team` | Team GUI / management |
| `/claim` | `/claim` | Claim current chunk |
| `/unclaim` | `/unclaim` | Unclaim chunk |
| `/lands` | `/lands` | Claims menu |
| `/map` | `/map` | Nearby claims map |
| `/nations` | `/nations …` | Nation management |
| `/wars` | `/wars …` | War management |
| `/tags` | `/tags` | Chat tags GUI |
| `/nick` | `/nick <display>` | Nickname (`donutsmpcore.nick.use`) |
| `/wb` | `/wb [on\|off]` | Auto welcome-back |
| `/gg` | `/gg [on\|off]` | Auto GG |
| `/imlive` | `/imlive <link>` | Announce live stream |

## Progression & stats

| Command | Usage | Notes |
|---------|-------|-------|
| `/stats` | `/stats [player]` | Stats GUI |
| `/progression` | `/progression …` | Stars / skills |
| `/progressionleaderboard` | `/plb …` | Progression LBs |
| `/collections` | `/collections [player]` | Collections |
| `/collectionsleaderboard` | `/clb …` | Collections LBs |
| `/playtime` | `/playtime [player]` | Playtime |
| `/playtimetop` | `/playtimetop` | Playtime top |
| `/leaderboards` | `/leaderboards` | General boards |
| `/recipes` | `/recipes [workstation]` | Recipe browser |
| `/profile` | `/profile [player]` | Profile / homes view |

## PvP

| Command | Usage | Notes |
|---------|-------|-------|
| `/duel` | `/duel <player>` | Challenge |
| `/queue` | `/queue [leave]` | Casual queue |
| `/leave` | `/leave` | Leave duel |

## QoL

| Command | Usage | Notes |
|---------|-------|-------|
| `/help` | `/help` | Info menu |
| `/rules` | `/rules` | Rules |
| `/media` | `/media` | Media rank info |
| `/discord` | `/discord` | Discord link |
| `/ping` | `/ping [player]` | Latency |
| `/settings` | `/settings` | Player preferences |
| `/advent` | `/advent` | Advent calendar |
| `/crates` | `/crates` | Crates GUI |
| `/trashcan` | `/trash` | Dispose items |
| `/enderchest` | `/ec` | Ender chest |
| `/repair` | `/repair [hand\|all]` | Repair |
| `/rename` | `/rename <name>` | Rename held item |
| `/enchant` | `/enchant <enchant> [level]` | Enchant held item |
| `/nv` | `/nv` | Night vision |
| `/workbench` / `/craft` / `/anvil` / … | Virtual stations | See [Player QoL](../features/player-qol.md) |
| `/reports` | `/reports <user> <reason>` | Report a player |

# Staff commands

Most staff nodes default to `false` in `plugin.yml` — **OP does not auto-grant them**. Assign via LuckPerms.

Targeting other players often also needs `donutsmpcore.staff.others`.

## Moderation

| Command | Permission | Usage |
|---------|------------|-------|
| `/offend` | `donutpunishments.offend` | `/offend <player> <reason> [time]` |
| `/unban` | `donutpunishments.unban` | `/unban <player \| banid>` |
| `/freeze` | `donutsmpcore.staff.freeze` | `/freeze <player>` |
| `/reports` | (player) | Submit report |
| `/seereports` | `donutsmpcore.seereports` | Staff report queue |
| `/wipe` | `donutsmpcore.admin.wipe` | Wipe GUI for player data |
| `/kill` | `donutsmpcore.kill` | Kill with confirmation GUI |

## Player care

| Command | Permission | Usage |
|---------|------------|-------|
| `/heal` | `donutsmpcore.staff.heal` | `/heal [player]` (also extinguishes) |
| `/feed` | `donutsmpcore.staff.feed` | `/feed [player]` |
| `/extinguish` | `donutsmpcore.staff.extinguish` | `/extinguish [player]` |
| `/hat` | `donutsmpcore.staff.hat` | `/hat [player]` — wear that player's skull (self if omitted) |
| `/head` | `donutsmpcore.staff.head` | `/head [player]` — get that player's skull item (self if omitted) |
| `/air` | `donutsmpcore.staff.air` | `/air [player]` |
| `/fly` | `donutsmpcore.staff.fly` | `/fly [player]` |
| `/flyspeed` | `donutsmpcore.staff.flyspeed` | `/flyspeed <1-10> [player]` |
| `/god` | `donutsmpcore.staff.god` | `/god [player]` |
| `/nv` | `donutsmpcore.nv` | Night vision |

## Gamemode

| Command | Permission |
|---------|------------|
| `/gmc` `/gma` `/gms` `/gmsp` | `donutsmpcore.staff.gamemode` |

## Teleport

| Command | Permission | Notes |
|---------|------------|-------|
| `/tp` | `donutsmpcore.staff.tp` | Teleport to player (offline uses last logout location) |
| `/tphere` | `donutsmpcore.staff.tphere` | Pull player (offline applies on next join) |
| `/tppos` | `donutsmpcore.staff.tppos` | Coordinates |
| `/tpo` `/tpohere` `/tpopos` | same as tp/tphere/tppos | Force variants |
| `/jump` | `donutsmpcore.staff.jump` | Top of looked block |
| `/findplayer` | — | Locate / TP to player |

## Inventory & items

| Command | Permission | Notes |
|---------|------------|-------|
| `/invsee` | `donutsmpcore.staff.invsee` | View inventory |
| | `…invsee.edit` | Allow editing |
| | `…invsee.preventmodify` | Block others editing you |
| | `…invsee.location` | Map / TP from GUI |
| `/i` | `donutsmpcore.staff.item` | `/i <item> [amount] [player]` |
| `/enderchest` | `donutsmpcore.enderchest.use` (+ others node if present) | Open EC |
| `/repair` | `repair.use` / `.all` / `.others` | Repair targets |
| `/donutinvs` | `donutinvs.restore` | `/donutinvs restore <player>` |
| `/cmihomes` | `donuthomes.cmi` | Legacy CMI homes |

## Utility

| Command | Permission | Notes |
|---------|------------|-------|
| `/broadcast` (`/bc`, `/bcast`) | `donutsmpcore.staff.broadcast` | Server-wide announcement |
| `/near` | `donutsmpcore.staff.near` | `/near [distance]` — nearby players (default 300) |
| `/clearlag` | `donutsmpcore.clearlag` | `/clearlag [now\|reload]` |
| `/spawnstash` | `donutsmpcore.spawnstash` | Fake stash bait |
| `/unspawnstash` | `donutsmpcore.spawnstash` | Remove bait |
| `/nick` | `donutsmpcore.nick.use` / `.others` | Set nicknames |
| `/wb` `/gg` | `donutsmpcore.karma.admin` for others | Toggle auto messages |
| `/ping` | — | Check latency |

See also [Staff tools](../features/staff-tools.md) and [Permissions](../admin/permissions.md).

# Permissions

Source of truth: `src/main/resources/plugin.yml`.

## Important default behavior

Bukkit defaults undeclared permissions to OP. OpenDonut **explicitly declares** many staff nodes with `default: false` so `/op` alone does **not** grant them. Always use LuckPerms (or similar) for staff.

Example: `donutsmpcore.respawnrtp.bypass` is `default: false` even for operators.

## Homes

| Node | Default | Meaning |
|------|---------|---------|
| `donuthomes.<N>` (1–100) | `1` true; others false | Max home slots (highest N wins) |
| `donuthomes.unlimited` | false | Infinite homes (admins) |
| `donuthomes.use` | true | Legacy; no longer gates `/sethome` |
| `donuthomes.cmi` | false | `/cmihomes` |

## Claims

| Node | Default |
|------|---------|
| `donutsmpcore.claims.use` | true |
| `donutsmpcore.claims.claim` | true |
| `donutsmpcore.claims.unclaim` | true |
| `donutsmpcore.claims.map` | true |
| `donutsmpcore.claims.admin` | false |

## Staff toolkit

| Node | Default |
|------|---------|
| `donutsmpcore.staff.heal` | false |
| `donutsmpcore.staff.feed` | false |
| `donutsmpcore.staff.extinguish` | false |
| `donutsmpcore.staff.hat` | false |
| `donutsmpcore.staff.head` | false |
| `donutsmpcore.staff.fly` | false |
| `donutsmpcore.staff.flyspeed` | false |
| `donutsmpcore.staff.god` | false |
| `donutsmpcore.staff.gamemode` | false |
| `donutsmpcore.staff.tphere` | false |
| `donutsmpcore.staff.tp` | false |
| `donutsmpcore.staff.tppos` | false |
| `donutsmpcore.staff.freeze` | false |
| `donutsmpcore.staff.broadcast` | false |
| `donutsmpcore.staff.near` | false |
| `donutsmpcore.staff.jump` | false |
| `donutsmpcore.staff.item` | false |
| `donutsmpcore.staff.invsee` | false |
| `donutsmpcore.staff.invsee.edit` | false |
| `donutsmpcore.staff.invsee.preventmodify` | false |
| `donutsmpcore.staff.invsee.location` | false |
| `donutsmpcore.staff.others` | false |

## Player QoL

| Node | Default |
|------|---------|
| `donutsmpcore.workbench` | true |
| `donutsmpcore.enderchest.use` | true |
| `donutsmpcore.repair.use` | true |
| `donutsmpcore.repair.all` | false |
| `donutsmpcore.repair.others` | false |
| `donutsmpcore.trash.use` | false |
| `donutitems.rename` | true |
| `donutitems.enchant` | true |
| `donutitems.enchant.unsafe` | false |
| `donutback.use.back` | true |
| `donutback.use.death` | true |

### Rename style / color nodes

Fine-grained `donutitems.rename.style.*` and `donutitems.rename.color.*` (including `.hex`) default to `false`. Grant the colors you want VIP ranks to use.

## Economy / cosmetics / content

| Node | Default |
|------|---------|
| `donutcredits.use` | true |
| `donutcredits.pay` | true |
| `donutcredits.admin` | false |
| `donuttags.admin` | false |
| `donutalias.admin` | false |
| `donutsmpcore.nick.use` | false |
| `donutsmpcore.nick.others` | false |
| `donutsmpcore.playtime` | true |
| `donutsmpcore.playtime.others` | true |
| `donutsmpcore.stats.others` | true |
| `donutsmpcore.collections` | true |
| `donutsmpcore.collections.others` | true |
| `donutsmpcore.recipes` | true |
| `donutsmpcore.recipes.refresh` | op |

## Auction (config-driven)

| Node | Effect |
|------|--------|
| `donutsmpcore.auction.limit.<N>` | Override listing limit |
| `donutsmpcore.auction.unlimited` | Bypass listing limits |

## Streaming

| Node | Default |
|------|---------|
| `donutcc.live.go-live` | false |
| `donutcc.live.go-live.others` | op |
| `donutcc.live.streamer` | op |

## Admin / misc

| Node | Default |
|------|---------|
| `donutcore.admin` | false |
| `donutrtp.use` | (command permission) |
| `donutpunishments.offend` / `.unban` | command-declared |
| `donutsmpcore.serversettings` | op |
| `donutsmpcore.progression.admin` | false |
| `donutsmpcore.progression.syncstats` | op |
| `donutsmpcore.withertoggle` | op |
| `donutsmpcore.explosiontoggle` | op |
| `donutsmpcore.collections.syncstats` | op |
| `donutinvs.restore` | false |
| `donutsmpcore.respawnrtp.bypass` | false |
| `donutsmpcore.karma.admin` | op |
| `donutsmpcore.clearlag` | command-declared |
| `donutsmpcore.spawnstash` | command-declared |
| `donutsmpcore.seereports` | command-declared |
| `donutsmpcore.admin.wipe` | command-declared |
| `donutsmpcore.kill` | command-declared |

See [LuckPerms setup](luckperms.md) for ready-made group examples.

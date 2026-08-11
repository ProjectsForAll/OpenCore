# LuckPerms setup

OpenDonut soft-depends on LuckPerms for prefixes, chat, and leaderboard rank rewards.

## Recommended groups

### `default` (players)

```
donutrtp.use
donuthomes.1
donutsmpcore.claims.use
donutsmpcore.claims.claim
donutsmpcore.claims.unclaim
donutsmpcore.claims.map
donutsmpcore.workbench
donutsmpcore.enderchest.use
donutsmpcore.repair.use
donutitems.rename
donutitems.enchant
donutback.use.back
donutback.use.death
donutsmpcore.playtime
donutsmpcore.playtime.others
donutsmpcore.stats.others
donutsmpcore.collections
donutsmpcore.collections.others
donutsmpcore.recipes
donutcredits.use
donutcredits.pay
```

### `vip` (example)

```
donuthomes.3
donutsmpcore.auction.limit.48
donutitems.rename.color.gold
donutitems.rename.color.aqua
donutitems.rename.color.hex
donutsmpcore.nick.use
donutsmpcore.trash.use
donutsmpcore.repair.all
```

### `helper`

```
donutsmpcore.staff.heal
donutsmpcore.staff.feed
donutsmpcore.staff.extinguish
donutsmpcore.staff.hat
donutsmpcore.staff.head
donutsmpcore.staff.freeze
donutsmpcore.staff.tp
donutsmpcore.staff.tphere
donutsmpcore.seereports
donutsmpcore.staff.others
```

### `mod`

Inherit helper, plus:

```
donutsmpcore.staff.invsee
donutsmpcore.staff.invsee.edit
donutsmpcore.staff.invsee.location
donutsmpcore.staff.gamemode
donutsmpcore.staff.fly
donutsmpcore.staff.god
donutpunishments.offend
donutpunishments.unban
donutsmpcore.kill
donutsmpcore.staff.item
donutsmpcore.staff.broadcast
donutinvs.restore
```

### `admin`

```
donutcore.admin
donutsmpcore.serversettings
donutsmpcore.claims.admin
donutcredits.admin
donuttags.admin
donutalias.admin
donutsmpcore.progression.admin
donutcc.live.streamer
donutsmpcore.admin.wipe
donuthomes.unlimited
# plus full staff set
```

## Homes scaling

Grant the highest slot permission you want:

```
/lp group vip permission set donuthomes.10 true
```

## Auction limits

```
/lp group mvp permission set donutsmpcore.auction.limit.64 true
/lp group sponsor permission set donutsmpcore.auction.unlimited true
```

## Leaderboard ranks

When `features.leaderboard-ranks-enabled: true`, configure group rewards in `leaderboards.yml`. Ensure those LuckPerms groups exist before enabling.

## Chat prefixes

With `chat.custom-format.enabled: true`, `%prefix%` / `%suffix%` come from LuckPerms. Hex colors in LP prefixes are supported.

# Staff tools

Readable implementation lives under `gg.drak.opendonut.staff` with offline-player support for many actions.

## Toolkit summary

Healing & movement: `/heal`, `/feed`, `/extinguish`, `/air`, `/fly`, `/flyspeed`, `/god`, `/jump`  
Gamemode: `/gmc`, `/gma`, `/gms`, `/gmsp`  
Teleport: `/tp`, `/tphere`, `/tppos`, `/tpo*`

`/tp` to an offline player uses their last logout location. `/tphere` and `/tppos` on an offline player store a pending location that is applied when they next join.  
Inventory: `/invsee`, `/i`, `/hat`, `/head`  
Moderation: `/freeze`, `/offend`, `/unban`, `/wipe`, `/kill`  
Utility: `/broadcast`, `/findplayer`, `/clearlag`, `/spawnstash`

Full tables: [Staff commands](../commands/staff.md) and [Permissions](../admin/permissions.md).

## Invsee details

| Permission | Effect |
|------------|--------|
| `donutsmpcore.staff.invsee` | Open |
| `.edit` | Modify contents |
| `.preventmodify` | Block others editing you |
| `.location` | Show location / teleport control |

## Freeze

`/freeze <player>` — locks the target for staff review (movement/interaction restrictions applied by the freeze manager).

## Inventory restore

When `inventory-backup.enabled: true`:

```
/donutinvs restore <player>
```

Permission: `donutinvs.restore`  
See [Inventory backup](inventory-backup.md).

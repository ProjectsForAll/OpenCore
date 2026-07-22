# Quick start

Minimal path to a playable OpenDonut SMP.

## 1. Install jars

See [Installation](installation.md). Confirm both OpenDonut jars and packetevents load without errors.

## 2. Single-server defaults

In `plugins/OpenDonut/config.yml`:

```yaml
server-id: "survival-1"

database:
  type: sqlite

redis:
  enabled: false

economy:
  enabled: true          # only if you want OpenDonut's Vault economy
  starting-balance: 1000.0

features:
  # leave most true; disable what you don't want
  enderchest-enabled: false
```

## 3. Point RTP at your worlds

Edit `donutrtpconfig.yml`:

```yaml
overworld:
  world-name: "world"        # your overworld
nether:
  world-name: "world_nether"
end:
  world-name: "world_the_end"
```

## 4. Set spawn

```
/setspawn <id|name>
```

Players can then use `/spawn`.

## 5. Basic player perms (LuckPerms)

Typical default group grants:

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
donutsmpcore.collections
donutsmpcore.recipes
donutcredits.use
donutcredits.pay
```

Staff nodes are **not** OP-granted by default for many staff tools — see [Permissions](../admin/permissions.md).

## 6. Smoke test

| Action | Command |
|--------|---------|
| Money | `/bal`, `/pay` |
| Homes | `/sethome`, `/homes` |
| RTP | `/rtp` |
| Shop | `/shop` |
| Team | `/team` |
| Claim | `/claim`, `/map` |
| Stats | `/stats` |
| Help | `/help` |

## 7. Optional polish

- Scoreboard lines in `config.yml` → `scoreboard`
- Chat format in `config.yml` → `chat.custom-format`
- Crate placement + `/crateeditor`
- Shop contents via `/shopeditor`
- Live toggles via `/serversettings` (ops)

Next: [Configuration overview](../configuration/overview.md).

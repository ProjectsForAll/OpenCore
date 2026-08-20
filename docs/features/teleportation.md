# Homes, TPA, spawn & warps

## Feature toggles

```yaml
features:
  homes-enabled: true
  tpa-enabled: true
```

Shared warmup:

```yaml
tpa:
  request-timeout: 60
  teleport-countdown: 5   # 0 = instant
```

## Homes

| Command | Description |
|---------|-------------|
| `/homes` / `/home` | Open GUI or teleport by name |
| `/sethome [name]` | Set next free slot |
| `/delhome <number\|name>` | Delete |

Permissions: `donuthomes.<N>` control max slots (highest granted N wins; scanned up to 100).
Examples: `donuthomes.5`, `donuthomes.10`, `donuthomes.25`.
`donuthomes.unlimited` grants infinite homes (admins).

GUI: `/homes` shows the first 5 set homes. If more than 5 are set, an **All Homes** button opens a paginated list.

### Legacy CMI homes

```yaml
cmi-homes:
  database-path: plugins/CMI/cmi.sqlite.db
```

`/cmihomes [player]` — requires `donuthomes.cmi`.

## TPA

| Command | Description |
|---------|-------------|
| `/tpa <player>` | Request to go to them |
| `/tpahere <player>` | Request they come to you |
| `/tpaccept [player]` | Accept |
| `/tpauto` | Auto-accept toggle |
| `/tpacancel [player]` | Cancel outgoing |

GUI: `guis/tpa/tpagui.yml`

## Spawn

```yaml
spawns:
  auto-refresh: true
  show-remote-spawns: true
  first-join-spawn-enabled: false
  respawn-to-spawn-enabled: false
  respect-bed-spawn: true
  respawn-server: ""
```

| Command | Permission |
|---------|------------|
| `/spawn [spawn-id]` | players — omit the ID to open the spawn menu |
| `/setspawn` | `donutcore.admin` |
| `/donutcorewand` | `donutcore.admin` |

## Warps

`/warp <destination>` (`/warps`) — preset locations. Toggle via `commands.warp` if present.

## Back

| Command | Permission |
|---------|------------|
| `/back` | `donutback.use.back` |
| `/dback` | `donutback.use.death` |

Both are allowed during combat by default (`combat.allowed-commands`).

Logout, `/back`, and `/dback` locations are saved to the database. They survive reconnects, and staff `/tp` to an offline player uses the last logout location (or an admin-updated pending location from `/tphere` / `/tppos`).

## Double jump

```yaml
double-jump:
  enabled: true
  require-worldguard-region: true
```

When WG is required: `/rg flag set <region> double-jump-allowed allow`

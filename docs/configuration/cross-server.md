# Redis & cross-server

OpenDonut can run on a single Paper node or across a Velocity/BungeeCord network.

## Prerequisites

1. Unique `server-id` on every backend.
2. Shared **MySQL** (recommended) for persistent player data.
3. Optional **Redis** for real-time locks and sync flags.
4. Accurate `world-servers` map (world name → proxy server name).

## Redis

```yaml
redis:
  enabled: false
  host: "localhost"
  port: 6379
  password: ""
  timeout: 2000
```

Enable Redis when you need any of:

- Combat tag following players across `/server`
- Expanded ender chest open-locks across nodes
- Cross-server RTP region selection
- Border-bridge transfers near the world border
- Other sync features that document Redis as required

## Inventory sync

```yaml
cross-server:
  inventory-sync: false
```

When `true`, quitting one backend and joining another restores inventory, armor, XP, health, and food. Requires a shared database. Keep **off** for single-server installs.

## Combat cross-server

```yaml
combat:
  cross-server-enabled: false
```

Requires `redis.enabled: true`. Mid-fight transfers keep the combat timer; full disconnect may mark a pending kill on next login.

## Ender chest

```yaml
features:
  enderchest-enabled: true   # 54-slot EC
enderchest:
  cross-server-enabled: true # needs Redis
```

## RTP regions GUI

In `donutrtpconfig.yml`:

```yaml
regions:
  enabled: true
  servers:
    na:
      server-id: "survival-na"
```

Requires Redis for transfers. Each `server-id` must match that backend's `config.yml` `server-id`.

## Border bridge

```yaml
border-bridge:
  enabled: true
  target-server: "survival-2"
  trigger-distance: 2.0
  respect-combat-tag: true
```

Players near the world border are sent to `target-server`. Bypass permission defaults to `donutsmpcore.borderbridge.bypass`.

## Safety

- Test with two staging backends before production.
- Never point two different `server-id`s at conflicting world ownership without understanding transfer routes.
- Keep Redis passworded on public networks.

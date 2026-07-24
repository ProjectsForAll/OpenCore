# Explosion toggle

Server-wide switch that blocks all explosions while enabled.

## Commands

| Command | Description |
|---------|-------------|
| `/explosiontoggle on` | Disable explosions |
| `/explosiontoggle off` | Allow explosions |
| `/explosiontoggle status` | Show current state (including temp remaining) |
| `/explosiontoggle temp <duration>` | Disable explosions for a duration |

Duration units: `t` (ticks), `s`, `m`, `h`, `d` — e.g. `30t`, `10s`, `5m`, `2h`, `1d`.

Permission: `donutsmpcore.explosiontoggle` (default: op)

Alias: `/etoggle`

## Behavior

While enabled:

- Entity and block explosions are cancelled (TNT, creepers, beds, respawn anchors, crystals, fireballs, wither skulls, wind charges, etc.)
- Explosion damage to entities is cancelled
- Primed TNT / similar explosive entities are removed when their prime is blocked
- Firework rockets are left alone so elytra boosting still works

State persists in `explosiontoggle.yml`.

## Placeholder

- `%opendonut_status_explosiontoggle%` → `on` or `off`

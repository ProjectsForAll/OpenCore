# Wither toggle

Server-wide switch that blocks completing a wither spawn structure while enabled.

## Commands

| Command | Description |
|---------|-------------|
| `/withertoggle on` | Disable wither spawning |
| `/withertoggle off` | Allow wither spawning |
| `/withertoggle status` | Show current state (including temp remaining) |
| `/withertoggle temp <duration>` | Disable wither spawning for a duration |

Duration units: `t` (ticks), `s`, `m`, `h`, `d` — e.g. `30t`, `10s`, `5m`, `2h`, `1d`.

Permission: `donutsmpcore.withertoggle` (default: op)

## Behavior

While enabled, placing the final block of a wither structure is cancelled and the player is told:

> Spawning withers is currently disabled. Ask an admin to enable it for you.

State persists in `withertoggle.yml`.

## Placeholder

- `%opendonut_status_withertoggle%` → `on` or `off`

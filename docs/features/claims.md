# Claims, lands & map

Lands-style chunk claims owned by teams, with roles, rentals, upkeep, and optional web map.

Toggle: `features.claims-enabled` (also needs teams).

## Commands

| Command | Permission | Description |
|---------|------------|-------------|
| `/claim` | `donutsmpcore.claims.claim` | Claim standing chunk |
| `/unclaim` | `donutsmpcore.claims.unclaim` | Unclaim chunk |
| `/lands` (`/land`, `/l`) | `donutsmpcore.claims.use` | Claims menu |
| `/map` | `donutsmpcore.claims.map` | Chat map of nearby claims |

Admin bypass: `donutsmpcore.claims.admin`

## Config (`claims`)

| Key | Role |
|-----|------|
| `max-chunks-base` | Starting chunk cap |
| `max-members-base` | Starting member cap |
| `claim-cost` | Money cost per claim |
| `selection-tool` | e.g. `GOLDEN_HOE` |
| `upkeep-per-chunk` | Periodic cost |
| `upkeep-interval-minutes` | Upkeep schedule |
| `unclaim-on-failed-upkeep` | Auto-unclaim if unpaid |
| `tax-per-member` | Per-member tax |
| `web-map.enabled` | Web map export flag |
| `levels` | Score → max chunks/members tiers |

## Protection

Claims block building/interaction by non-members according to team roles/flags. Staff with `claims.admin` bypass.

## Related

- [Nations & wars](nations-wars.md)
- [Teams](teams.md)

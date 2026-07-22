# Troubleshooting

## Plugin fails to enable

| Symptom | Check |
|---------|-------|
| Missing dependency | Install **packetevents** and **OpenDonut-Libs** |
| Wrong load order | Libs jar must be present; it declares `loadbefore: [OpenDonut]` |
| Java version | Server must run **Java 21** |
| API mismatch | Paper **1.21+** |

## Economy balances wrong / zero

- If another plugin already provides Vault economy, keep `economy.enabled: false`.
- Confirm Vault is installed and `/bal` is OpenDonut's (or your intended) provider.
- Check `starting-balance` only applies to new accounts.

## RTP fails / unsafe locations

- Verify `donutrtpconfig.yml` world names match `/world list`.
- Lower `min-radius` or expand `max-radius`.
- Ensure Y bounds include valid surfaces for that dimension.
- Watch console for location pool / chunk load warnings.

## Homes not saving

- `features.homes-enabled: true`
- Player has `donuthomes.<n>` for at least 1 slot
- Database writable (SQLite file permissions / MySQL grants)

## Claims not protecting

- `features.claims-enabled: true` and `features.teams-enabled: true`
- Player is in a team
- Staff with `donutsmpcore.claims.admin` bypass protection by design

## Chat format not applying

- `features.chat-hover-enabled` and/or `chat.custom-format.enabled`
- Conflict with LPC / Essentials chat — disable one side
- PlaceholderAPI installed if format uses PAPI placeholders

## Cross-server inventory loss

- `cross-server.inventory-sync: true` on **all** backends
- Shared MySQL with identical credentials
- Unique `server-id` values
- Players fully quit before transferring (no crash mid-write)

## Redis errors

- `redis.enabled: true` only when Redis is reachable
- Firewall / password / DB index
- Disable Redis-dependent features if running single-server

## Crates / holograms missing

- `/resetcratesall` then re-place
- Confirm `features.crates-enabled`
- Check crate `location` entries in `config.yml`

## Placeholders show blank

- PlaceholderAPI present
- Expansion registered (`%opendonut_*%`)
- Auto-install list under `placeholderapi.auto-install-expansions` ran successfully (`/papi list`)

## Still stuck?

1. Enable relevant `debug` flags (e.g. anti-health-indicator debug).
2. Reproduce with a fresh OP account and minimal plugins.
3. Capture the full enable stack trace from logs.

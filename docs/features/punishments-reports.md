# Punishments & reports

## Punishments

Config section: `donutpunishments` (ban ID format, appeal text, Discord webhook).

| Command | Permission | Usage |
|---------|------------|-------|
| `/offend` | `donutpunishments.offend` | `/offend <player> <reason> [time]` |
| `/unban` | `donutpunishments.unban` | `/unban <player \| banid>` |

Aliases: `/unoffend` for unban.

Configure webhook URLs carefully — treat them as secrets (do not commit production webhooks).

## Reports

| Command | Permission | Usage |
|---------|------------|-------|
| `/reports` | players | `/reports <user> <reason>` |
| `/seereports` | `donutsmpcore.seereports` | Staff queue GUI |

Use reports together with freeze / invsee for investigations.

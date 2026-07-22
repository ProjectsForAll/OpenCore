# Credits

Credits are an admin-granted currency (often representing real-money store credit), separate from Vault economy and shards.

## Config

```yaml
credits:
  enabled: true
  payment-request-timeout-seconds: 60
```

## Commands

| Command | Permission | Use |
|---------|------------|-----|
| `/credits` | `donutcredits.use` | Balance / get |
| `/credits pay\|ask\|accept\|deny` | `donutcredits.pay` | Peer transfers & requests |
| `/credits set\|add\|remove` | `donutcredits.admin` | Admin adjust |
| `/creditshop` | `donutcredits.use` | Shop GUI |
| `/creditseditor` | `donutcredits.admin` | Edit shop |

## Placeholder

`%opendonut_credits%` — formatted balance (PlaceholderAPI).

## Notes

- Payment requests expire after `payment-request-timeout-seconds`.
- Keep credits admin-only for earning; selling packages via `/creditshop` is the usual sink/source pattern.

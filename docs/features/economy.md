# Economy & money

OpenDonut can register a Vault economy provider (`DonutEconomy`) when enabled.

## Config

```yaml
economy:
  enabled: false
  currency-name: "Dollar"
  currency-name-plural: "Dollars"
  starting-balance: 0.0
```

**Leave `enabled: false`** if Essentials, CMI, or another Vault economy already owns balances.

## Commands

| Command | Description |
|---------|-------------|
| `/balance` (`/bal`, `/money`) | Check balance |
| `/pay <player> <amount>` | Pay a player |
| `/eco` (`/economy`) | Admin give/take/set (`donutcore.admin`) |
| `/baltop` | Richest players |

## Related systems that spend / earn money

- Server shop & sell GUI
- Auction house
- Orders
- Bounties
- Claim costs / upkeep / tax (`claims.*`)
- Duels (if wagering is configured in your setup)

## Placeholders

With PlaceholderAPI + Vault expansion:

- `%vault_eco_balance%`
- `%vault_eco_balance_formatted%`

Scoreboard defaults already use these.

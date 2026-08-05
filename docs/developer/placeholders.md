# Placeholders

## OpenDonut expansion

Identifier: `opendonut`  
Class: `gg.drak.opendonut.display.OpenDonutPlaceholderExpansion`  
Requires: PlaceholderAPI

| Placeholder | Description |
|-------------|-------------|
| `%opendonut_credits%` | Credits balance (formatted) |
| `%opendonut_karma%` | Karma |
| `%opendonut_status_withertoggle%` | Wither toggle status (`on` / `off`) |
| `%opendonut_status_explosiontoggle%` | Explosion toggle status (`on` / `off`) |
| `%opendonut_star_emoji%` | Star emoji |
| `%opendonut_star_level%` | Star level |
| `%opendonut_star_exp%` | Total weighted star exp |
| `%opendonut_star_exp_<type>%` | Exp for a gainer type |
| `%opendonut_user_displayname%` | Formatted display name (online) |
| `%opendonut_user_nickname%` | Nick or username (online) |
| `%opendonut_tag%` | Active chat tag (empty if none) |
| `%opendonut_tag_left%` | `" "` + tag when active, otherwise empty |
| `%opendonut_tag_right%` | tag + `" "` when active, otherwise empty |

### Star exp types

`broken_blocks`, `placed_blocks`, `kills`, `mob_kills`, `fish_caught`, `items_enchanted`, `chat_messages`, `items_crafted`, `joins`, `elytra_flight`, `walking`, `swimming`, `items_picked_up`, `items_dropped`

## Auto-installed expansions

```yaml
placeholderapi:
  auto-install-expansions:
    - Vault
    - Player
    - Statistic
```

Downloaded from the PAPI eCloud on first enable when missing.

## Legacy / scoreboard placeholders

Stock scoreboard lines also reference identifiers such as:

- `%donutsmpcore_shards%`
- `%donutsmpcore_keyall%`
- `%donutsmpcore_playtime%`
- `%donutcore_team%`
- `%vault_eco_balance_formatted%`
- `%statistic_player_kills%`
- `%statistic_deaths%`
- `%player_ping%`

Ensure the corresponding expansions / plugin hooks are present.

## Chat format

When `chat.custom-format.placeholderapi` is true, any PAPI placeholder can be embedded in `chat.custom-format.format`.

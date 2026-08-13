# Feature toggles

All keys live under `config.yml` → `features:`.

They can also be flipped live with `/serversettings` (permission `donutsmpcore.serversettings`).

## Master list

| Key | Default (repo) | What it controls |
|-----|----------------|------------------|
| `shop-enabled` | `true` | `/shop` and shop GUI |
| `sell-enabled` | `true` | `/sell`, sell history |
| `shardshop-direct` | `true` | `/shardshop` shortcut |
| `shards-enabled` | `true` | Shards currency systems |
| `tpa-enabled` | `true` | TPA command suite |
| `homes-enabled` | `true` | Homes GUI + set/del |
| `teams-enabled` | `true` | `/team` |
| `bounty-enabled` | `true` | `/bounty` |
| `auction-enabled` | `true` | `/ah` |
| `worth-enabled` | `true` | `/worth` + price lore |
| `rtp-enabled` | `true` | `/rtp` |
| `rtp-overworld-enabled` | `true` | `/rtp` to the overworld |
| `rtp-nether-enabled` | `true` | `/rtp` to the nether |
| `rtp-end-enabled` | `true` | `/rtp` to the end |
| `stats-enabled` | `true` | `/stats` |
| `leaderboards-enabled` | `true` | Leaderboard GUIs |
| `leaderboard-ranks-enabled` | `true` | LuckPerms rank rewards from boards |
| `orders-enabled` | `true` | `/order` |
| `crates-enabled` | `true` | Crate system |
| `afk-zones-enabled` | `true` | AFK zones |
| `profile-enabled` | `true` | `/profile` |
| `duels-enabled` | `true` | Duels + queue |
| `rtp-zone-enabled` | `true` | RTP stand zones |
| `chat-hover-enabled` | `true` | Custom chat hover format |
| `enderchest-enabled` | **`false`** | Expand EC to 54 slots |
| `workbenches-enabled` | `true` | Virtual workbenches |
| `respawn-kit-enabled` | `true` | Chainmail respawn kit |
| `claims-enabled` | `true` | Claims / lands / nations / wars |
| `progression-enabled` | `true` | Cosmetic star progression |
| `collections-enabled` | `true` | Collections menus |
| `recipes-enabled` | `true` | `/recipes` browser |
| `karma-enabled` | `true` | Chat karma |
| `bat-phantom-membrane-drops` | `false` | Bats drop phantom membrane |
| `shop.use-real-max-stack-size` | `true` | Shop stack-size behavior |

## Recommended production profiles

### Minimal survival

Disable: `duels`, `auction`, `orders`, `afk-zones`, `advent` (via `commands`), `credits` (separate section), `leaderboard-ranks`.

### Network (Velocity/Bungee)

Keep shared MySQL, enable Redis only for systems you need (`combat.cross-server-enabled`, `enderchest.cross-server-enabled`, RTP regions, border bridge).

### Chat plugin coexistence

Set `chat-hover-enabled: false` (and/or `chat.custom-format.enabled: false`) if LPC / EssentialSX Chat / another formatter owns chat.

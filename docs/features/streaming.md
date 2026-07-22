# Stream / go-live

Announce when a registered streamer goes live with a clickable link.

## Commands

| Command | Permission | Usage |
|---------|------------|-------|
| `/imlive <link> [streamer]` | `donutcc.live.go-live` (+ `.others`) | Announce |
| `/streamer <add\|remove\|list> [player]` | `donutcc.live.streamer` | Manage list |

Aliases: `/live`, `/golive`, `/streamers`

## Suggested setup

1. `/streamer add <player>` for approved creators
2. Grant `donutcc.live.go-live` to that group
3. Streamers run `/imlive https://…` when starting a broadcast

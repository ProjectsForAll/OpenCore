# Teams

Toggle: `features.teams-enabled`

## Commands

`/team` (`/t`, `/teams`) — team management GUI and subcommands.

GUI: `guis/teamgui.yml`

## Team colors

```yaml
team-colors:
  member: "&a"
  enemy: "&c"
  no-team: "&7"
```

Used for nametag / display differentiation.

## Integration

- Claims require a team (`features.claims-enabled`)
- Scoreboard line can show `%donutcore_team%`
- Public API: `OpenDonutAPI.get().getTeamManager()` — see [Developer API](../developer/api.md)

## Typical player flow

1. Create or join a team via `/team`
2. Invite members
3. `/claim` chunks for the team
4. Optionally form a nation / declare war

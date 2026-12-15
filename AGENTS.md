# OpenCore

> **Note:** This file was written specifically for Claude (Claude Code), so
> some wording may not fit other agents exactly — e.g. Claude-specific tool
> names, skills, or features. Interpret those in terms of your own equivalents.
>
> The master copy of the global rules these instructions build on lives at
> `{USER HOME}/.claude/CLAUDE.md` (e.g. `C:\Users\<user>\.claude\CLAUDE.md`).
> Read it as well; rules there apply unless this file overrides them.

## Commits

- **Co-author trailer check:** done 2026-12-15; no Claude co-author trailers
  remain in past commits. Skip this check.

## Permission names

Name permission nodes as `agent-docs/permission-docs.md` lays out:
`opencore.<feature>.<sub-feature>` for features and
`opencore.commands.<command>.<sub-feature>` for commands, with `default` for plain use
(`opencore.commands.rtp.default`). Subcommands of `/opencore` count as commands
(`opencore.commands.admin.permissions.list`). Check nodes through `PermissionHelper.has`.
When a node is renamed, put the new and old names in `PermissionHelper.RENAMED` (or
`RENAMED_PREFIXES`) so servers that granted the old name keep it.

## `/fly`: do not change this behavior

`/fly` has been reworked many times. The behavior below is what the owner wants.
Do not change it, "simplify" it, or base it on anything else unless the owner asks
for that change by name. The code is in `common/src/main/java/gg/drak/opencore/staff/`:
`StaffModule` (the `/fly CONTRACT` block, `hasFlying`, `setFlying`, `toggleFlying`) and
`PlayerStateCommands.Fly`.

### State check

`hasFlying(player)` is `player.getAllowFlight()`, the live flag and nothing else. It
is not `isFlying()`, not the remembered `StaffFlight` set and not a database value.

### Commands

| Command | Does |
|---|---|
| `/fly` | `setFlying(self, !hasFlying(self))` |
| `/fly true` | `setFlying(self, true)` |
| `/fly false` | `setFlying(self, false)` |
| `/fly <player>` | `setFlying(player, !hasFlying(player))` |
| `/fly <player> true` / `false` | `setFlying(player, true)` / `setFlying(player, false)` |

Usage string: `/fly ((true|false)|<player> (true|false))`. Others need
`opencore.staff.others`.

### Setting it

```java
FlightResult setFlying(Player player, boolean enabled) {
    // creative/spectator -> GAME_MODE, dungeon run -> IN_DUNGEON (nothing changes)
    if (enabled == hasFlying(player)) return ALREADY_SET;   // nothing changes
    if (enabled) {
        player.setAllowFlight(true);
        // NEVER player.setFlying(true): the player takes off by double-tapping jump.
    } else {
        player.setAllowFlight(false);
        player.setFlying(false);
    }
}

FlightResult toggleFlying(Player player) { return setFlying(player, !hasFlying(player)); }
```

`FlightResult` is `ENABLED`, `DISABLED`, `ALREADY_SET`, `GAME_MODE`, `IN_DUNGEON`;
each has its own message (`staff.fly-*` in `messages.yml`).

### What `StaffFlight` is for

`StaffFlight` remembers the value staff last asked for. It is saved to the database,
given back on join, world change, game mode change and leaving a dungeon run, and
tells double jump to keep away from that player's `allowFlight`. It is **never** what
`/fly` toggles from.

Offline players: `/fly <player>` flips their saved value; `/fly <player> true|false`
queues that value. Either applies at their next join.

Side effect of the live-flag check, accepted by the owner: where double jump has
already set `allowFlight`, a bare `/fly` reads as on and turns it off. Use
`/fly true` there.

# Server settings GUI

## Command

```
/serversettings
```

Aliases: `ssettings`, `livesettings`  
Permission: `donutsmpcore.serversettings` (default: op)

## What it does

Opens a live toggle GUI bound to many `config.yml` flags — especially `features.*` and related combat / progression / collections switches.

Use it to:

- Disable a buggy feature without a restart (where supported)
- A/B test systems on staging
- Quickly audit which modules are on

## What still needs a restart

Prefer a full restart after changing:

- `database.*`
- `redis.*`
- Soft-dependency presence
- World name / RTP structural settings
- Anything that registers listeners only at enable-time if the GUI notes it won't hot-reload

## Safety

Only trusted admins should have this permission — toggling claims, economy loops, or combat mid-wipe can confuse players.

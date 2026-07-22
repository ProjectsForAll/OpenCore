# Combat tag

## Config

```yaml
combat:
  enabled: true
  duration-seconds: 10
  kill-on-combat-log: true
  cross-server-enabled: false
  block-commands: true
  allowed-commands:
    - "/msg"
    - "/r"
    - "/reply"
    - "/tell"
    - "/back"
    - "/dback"
```

## Behavior

- Entering combat starts a countdown (`duration-seconds`).
- Quitting during combat can kill the player (`kill-on-combat-log`).
- Most commands are blocked while tagged; only `allowed-commands` pass.
- With Redis + `cross-server-enabled`, the tag can follow `/server` transfers; full disconnect may set a pending-kill flag.

## Admin tips

- Keep `/msg` and `/back` allowed so players can communicate and recover.
- Do not enable cross-server combat without Redis + unique `server-id`s.

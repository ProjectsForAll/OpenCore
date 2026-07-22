# Scoreboard & anti-health indicator

## Scoreboard

```yaml
scoreboard:
  enabled: true
  title: "..."
  update-interval: 20
  lines:
    - "..."
```

Uses FastBoard under the hood. Stock lines show money, shards, kills, deaths, keyall, playtime, team, and ping via PlaceholderAPI placeholders.

Tips:

- Keep line count reasonable for client FPS.
- Unique color codes at the end of lines avoid duplicate-line collapse.
- Install PAPI expansions listed under `placeholderapi.auto-install-expansions`.

## Anti health indicator

```yaml
anti-health-indicator:
  enabled: true
  debug: false
  fake-health: 20.0
```

Sends fake health via packets (packetevents) so clients cannot read real HP from the tab/nametag health indicators. Requires packetevents.

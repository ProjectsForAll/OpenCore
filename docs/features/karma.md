# Karma

Chat-based karma for welcoming players and saying GG. Shown in `/stats`.

Toggle: `features.karma-enabled`

## Config

```yaml
karma:
  welcome-back-amount: 5
  welcome-amount: 100
  gg-amount: 1
  join-window-seconds: 60
  death-window-seconds: 60
  welcome-back-cooldown-seconds: 600
  patterns:
    welcome-back: "(?i)^\\s*(w+e*l*c*o*m*e*\\s*b+a+c+k+|wb|...)[!?.]*\\s*$"
    welcome: "(?i)^\\s*(welcome|welc|...)[!?.]*\\s*$"
    gg: "(?i)^\\s*g+\\s*g+[!?.]*\\s*$"
```

Patterns are regex matched against the full trimmed chat message.

## Commands

| Command | Description |
|---------|-------------|
| `/wb [on\|off] [player]` | Auto welcome-back messages |
| `/gg [on\|off] [player]` | Auto GG messages |

Admin toggle for others: `donutsmpcore.karma.admin`

## Placeholder

`%opendonut_karma%`

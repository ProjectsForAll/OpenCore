# AFK zones

Toggle: `features.afk-zones-enabled`

Players enter configured zones and wait out a countdown for rewards.

## Config

```yaml
afk-zones:
  countdown-seconds: 30
```

## Commands

| Command | Permission | Use |
|---------|------------|-----|
| `/afk` | players | Zones GUI |
| `/afkzonewand` | `donutcore.admin` | Selection wand |
| `/afkzone <setlocation\|remove> <id>` | `donutcore.admin` | Manage zones |

GUI: `guis/afkzonesgui.yml`

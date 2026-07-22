# Inventory backup

Per-world inventory and XP snapshots for staff restore.

## Config

```yaml
inventory-backup:
  enabled: false
  max-snapshots-per-player: 100
  world-blacklist:
    - spawn
    - lobby
    - hub
  save-on-join: true
  save-on-leave: true
  save-on-container-open: true
  save-on-container-close: true
  save-on-teleport: true
  save-on-death: true
```

Optional `world-whitelist` (when set) tracks only listed worlds.

## Restore

```
/donutinvs restore <player>
```

Permission: `donutinvs.restore`

Opens a GUI of snapshots so staff can roll back inventories after grief, dupe investigations, or accidental voids.

## Storage impact

Frequent triggers + high player counts grow the database. Tune `max-snapshots-per-player` and world filters accordingly.

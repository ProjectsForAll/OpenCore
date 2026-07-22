# ClearLag & spawn stash

## ClearLag

```yaml
clearlag:
  enabled: true
  interval-minutes: 3
  warning-seconds: 10
  clear-message: "&8[&cClearLag&8] &7Cleared &c%count% &7items..."
  warning-message: "&8[&cClearLag&8] &7Clearing items in &c%seconds%..."
```

```
/clearlag [now|reload]
```

Permission: `donutsmpcore.clearlag`  
Aliases: `laggclear`, `gc`

## Spawn stash

Fake stash bait for catching ESP / Baritone users.

```
/spawnstash
/unspawnstash
```

Permission: `donutsmpcore.spawnstash`

Place near suspected cheat routes; remove when done investigating.

## Help / rules / media / discord / ping

| Command | GUI / note |
|---------|------------|
| `/help` | `guis/helpgui.yml` |
| `/rules` | `guis/rulesgui.yml` |
| `/media` | `guis/mediarankgui.yml` |
| `/discord` | Link message |
| `/ping` | Latency check |

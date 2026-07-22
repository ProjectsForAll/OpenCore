# Advent calendar

Daily reward calendar driven by console commands.

## Config

```yaml
advent:
  title: "Advent Calendar"
  rewards:
    day1:
      - "cratekeys give %player% common 1"
    day16:
      - "cratekeys give %player% prime 2"
      - "eco give %player% 1000"
    day24:
      - "cratekeys give %player% crimson 1"
```

`%player%` is replaced with the claiming player's name.

## Command

`/advent` (`/adventcalendar`)

Toggle availability via `commands.advent` if present in your config.

## Tips

- Use fully qualified console commands that exist on the server.
- Test day claims on a staging account near month boundaries.

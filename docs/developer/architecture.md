# Architecture notes

## Two jars

| Jar | Main class | Role |
|-----|------------|------|
| OpenDonut-Libs | `gg.drak.opendonut.core.OpenDonutLibsPlugin` | Declares Maven libs via Spigot `libraries:` (HikariCP, Jedis, Mongo, SQLite JDBC, Gson, …); vendors FoliaLib/SignGUI/FastBoard/ConfigUpdater. Loads at `STARTUP`. |
| OpenDonut | `gg.drak.opendonut.DonutSMPCore` | Gameplay, commands, GUIs, feature bootstraps |

Hard external dependency: **packetevents**.

## Readable vs relocated runtime

- Many feature package folders exist under `gg.drak.opendonut.*`.
- Newer systems (claims, progression, collections, credits, karma, tags, staff, …) have readable Java sources.
- Older systems often ship from a relocated upstream jar (`fromjar/DonutSMPCore.jar-out.jar` → package `gg.drak.opendonut`) with optional `skido.*` overrides patched at build time.

When documenting or debugging:

1. Prefer `plugin.yml` + `config.yml` for behavior contracts.
2. Check readable packages first for hooks/APIs.
3. Assume missing source in a feature folder means bytecode-backed logic.

## Bootstraps

`DonutSMPCore` registers feature bootstraps such as:

- Claims, Progression, Collections, Recipes
- ServerSettings, InventoryBackup, CMI homes
- Display (nick/PAPI), Credits, Karma, Stream, Playtime
- Shared leaderboard GUI bootstrap

## Data flow

```text
Player action
  → command / listener
  → service layer (readable) or skido handler
  → repository (SQL/Mongo) and/or YAML store
  → optional Redis pub/lock for cross-server
```

## Folia

`folia-supported: true` on both plugin descriptors. Prefer region-safe scheduling helpers from OpenDonut-Libs (FoliaLib) when adding new async work.

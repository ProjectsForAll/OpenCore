# Database

Configured in `config.yml` → `database`.

## Types

| Type | Best for |
|------|----------|
| `sqlite` | Single server (default) |
| `mysql` | Multi-server / proxy networks |
| `mongodb` | Alternate document backend |

```yaml
database:
  type: sqlite
  # Active season for progression / collections / leaderboard / player_stats.
  # Bump to start a fresh season; prior season rows remain in the DB.
  season: 1
  mysql:
    host: localhost
    port: 3306
    database: donutsmp
    username: root
    password: ""
    useSSL: false
  mongodb:
    uri: "mongodb://localhost:27017"
    database: "donutsmpcore"
```

## Season ID

Stats tables are scoped by `season_id` (part of the primary key):

- `donut_progression_players` / `donut_progression_stats` / `donut_progression_skills`
- `donut_collections` / `donut_collection_tier_claims`
- `donut_leaderboard_stats`
- `player_stats` (cross-server Bukkit sync)

On startup, if a legacy table has no `season_id` column, OpenDonut rebuilds it and stamps existing rows with the configured `database.season` (default `1`). Runtime reads/writes use the configured season only.

## SQLite

- Zero external setup.
- Data lives under the plugin data folder as `database.db` (Hikari + sqlite-jdbc via OpenDonut-Libs).
- Not ideal for concurrent multi-server writes.

## MySQL

Use when:

- Multiple backends share player data
- `cross-server.inventory-sync` is enabled
- You expect high write volume

Create an empty database first; tables are managed by the plugin.

## MongoDB

Supported as `database.type: mongodb`. Some bulk admin operations (for example certain crate resets) may warn as unsupported on Mongo — prefer MySQL/SQLite for those workflows if you hit gaps. `/donutdb migrate` is not supported on MongoDB.

## Related stores

| Store | Config |
|-------|--------|
| Redis | Top-level `redis` — not a primary DB; used for locks/sync |
| CMI homes | `cmi-homes.database-path` → external CMI SQLite |
| YAML | Shops, GUIs, prices, rewards remain file-based |

## Engine switch tips

1. Dump the old database.
2. Stop all backends.
3. Point `database.*` at the new engine.
4. Start **one** node first and verify schema creation.
5. Bring remaining nodes online with identical credentials.

## `/donutdb migrate`

Permission: `donutsmpcore.donutdb` (default: op)

```
/donutdb migrate <SQLITE|MYSQL> <seasonId>
```

Copies **stats tables only** from the given **source** engine into the **active** `database.type` (the other engine), tagging rows with `<seasonId>`.

| Active type | Typical command | Effect |
|-------------|-----------------|--------|
| `mysql` | `/donutdb migrate SQLITE 1` | Read `plugins/.../database.db`, upsert into MySQL as season 1 |
| `sqlite` | `/donutdb migrate MYSQL 1` | Read MySQL (`database.mysql.*`), upsert into SQLite as season 1 |

Rules:

- Source must not equal the active engine.
- If the source table already has `season_id`, only rows for that season are copied.
- If the source is pre-season (no column), all rows are stamped as `<seasonId>` on insert.
- Destination rows for the same PK are upserted (overwrite).

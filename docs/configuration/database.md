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

## SQLite

- Zero external setup.
- Data lives under the plugin data folder (Hikari + sqlite-jdbc via OpenDonut-Libs).
- Not ideal for concurrent multi-server writes.

## MySQL

Use when:

- Multiple backends share player data
- `cross-server.inventory-sync` is enabled
- You expect high write volume

Create an empty database first; tables are managed by the plugin.

## MongoDB

Supported as `database.type: mongodb`. Some bulk admin operations (for example certain crate resets) may warn as unsupported on Mongo — prefer MySQL/SQLite for those workflows if you hit gaps.

## Related stores

| Store | Config |
|-------|--------|
| Redis | Top-level `redis` — not a primary DB; used for locks/sync |
| CMI homes | `cmi-homes.database-path` → external CMI SQLite |
| YAML | Shops, GUIs, prices, rewards remain file-based |

## Migration tips

1. Dump the old database.
2. Stop all backends.
3. Point `database.*` at the new engine.
4. Start **one** node first and verify schema creation.
5. Bring remaining nodes online with identical credentials.

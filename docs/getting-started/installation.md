# Installation

## Requirements

| Requirement | Version / notes |
|-------------|-----------------|
| Server | Paper (or Folia) **1.21+** |
| Java | **21** |
| OpenDonut-Libs | Same version as OpenDonut |
| BukkitOfUtils | **1.19.2+** (separate plugin) |
| packetevents | Installed as a separate plugin |

### Soft dependencies (optional)

Install only what you need:

| Plugin | Used for |
|--------|----------|
| Vault | Economy hooks / balance placeholders |
| Essentials | Soft-compat (economy fallback order) |
| PlaceholderAPI | Scoreboard, chat format, external placeholders |
| LuckPerms | Prefixes, leaderboard rank rewards, permissions |
| WorldGuard / FAWE | Double-jump regions, `/donutwg`, region tools |
| ProtocolLib / Via* / Geyser | Soft-compat for clients / protocols |

Full list: [Dependencies](../reference/dependencies.md).

---

## Install steps

1. Stop the server.
2. Copy into `plugins/`:
   - `BukkitOfUtils` **1.19.2+** jar
   - `OpenDonut-2.2-libs.jar` (must load before OpenDonut)
   - `OpenDonut-2.2.jar`
   - A current **packetevents** jar
3. Start the server once so default configs generate under `plugins/OpenDonut/`.
4. Stop again and edit:
   - `config.yml` — database, features, economy, combat, etc.
   - `donutrtpconfig.yml` — world names and RTP radii
   - `messages.yml` — player-facing text
5. Grant permissions via LuckPerms (see [LuckPerms setup](../admin/luckperms.md)).
6. Restart and verify with `/donutsmpcore` (alias `/dsc`) as an admin.

---

## Load order

`OpenDonut-Libs` declares:

```yaml
load: STARTUP
loadbefore: [OpenDonut]
```

Do not rename jars in a way that breaks plugin names (`OpenDonut-Libs` and `OpenDonut`).

---

## First-boot files

After the first run you should see (among others):

```
plugins/OpenDonut/
  config.yml
  messages.yml
  donutrtpconfig.yml
  itemprices.yml
  leaderboards.yml
  sellmultiplier.yml
  amethyst_tools.yml
  guis/
  rewards/
```

SQLite databases are created automatically when `database.type: sqlite`.

---

## Production checklist

- [ ] Set a unique `server-id` if you run multiple backends
- [ ] Choose database type (`sqlite` for single server; `mysql` for networks)
- [ ] Leave Redis disabled unless you need cross-server sync
- [ ] Leave `enderchest-enabled: false` until you understand 54-slot EC behavior
- [ ] Leave `economy.enabled: false` if another Vault provider already owns the economy
- [ ] Configure RTP world names in `donutrtpconfig.yml`
- [ ] Set spawn with `/setspawn`
- [ ] Place crates with `/crateadmin` / `/donutsmpcore setcrate` (as available)
- [ ] Review `features.*` and disable unused systems

Continue with [Quick start](quick-start.md).

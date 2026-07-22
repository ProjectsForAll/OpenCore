# Updating

## Before you update

1. Stop the server.
2. Back up:
   - `plugins/OpenDonut/` (all YAML + data)
   - Your SQL / Mongo database if not using the default SQLite file location
3. Note your current jar versions (`OpenDonut` and `OpenDonut-Libs` must match).

## Update steps

1. Replace **both**:
   - `OpenDonut-*.jar`
   - `OpenDonut-*-libs.jar`
2. Keep your existing `plugins/OpenDonut/` config folder.
3. Update **packetevents** if the release notes require a newer build.
4. Start the server and watch the console for migration / config-updater messages.
5. Diff any newly generated keys in `config.yml` against [config.yml reference](../configuration/config-yml.md).

## Compatibility notes

- **Java 21** and **Paper 1.21** remain the target platform.
- Config updater may append new keys; review `features.*` after major upgrades.
- Expanded ender chest (`enderchest-enabled`) preserves vanilla slots when disabled again — still test on a staging server before enabling in production.
- Cross-server setups: update all backends + shared DB schema together; keep Redis settings identical across nodes.

## Rolling back

1. Stop the server.
2. Restore previous jars **and** the backed-up `plugins/OpenDonut/` folder (and DB dump).
3. Start again.

Do not mix an old data folder with a much newer jar without reading release notes.

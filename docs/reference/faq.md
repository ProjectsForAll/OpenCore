# FAQ

## Is Folia supported?

Yes — both OpenDonut and OpenDonut-Libs declare `folia-supported: true`.

## Do I need MySQL?

No for a single server — use `database.type: sqlite`. Use MySQL for multi-server networks.

## Do I need Redis?

No for single-server. Enable Redis only for cross-server locks/sync features.

## Why don't OP staff commands work?

Many staff permissions are `default: false` on purpose. Grant them with LuckPerms. See [Permissions](../admin/permissions.md).

## Can I disable systems I don't use?

Yes — `features.*` kill-switches and `/serversettings`. See [Feature toggles](../configuration/feature-toggles.md).

## Does progression give PvP advantages?

No. Stars/skills are cosmetic / tracking only.

## Safe to enable 54-slot ender chests?

Yes if you understand the dual storage model; default is **off**. Disabling later keeps vanilla slot items.

## Where do I edit shops and crates?

Prefer `/shopeditor` and `/crateeditor`. See [Editors](../admin/editors.md).

## Which jar do players need?

Neither — this is a **server** plugin. Install both OpenDonut jars + packetevents on the Paper/Folia server.

## Where is the public API?

`gg.drak.opendonut.api.OpenDonutAPI` — currently exposes team lookups. See [API](../developer/api.md).

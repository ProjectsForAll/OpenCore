# Public API

Package: `gg.drak.opendonut.api`

## Access

```java
import gg.drak.opendonut.api.OpenDonutAPI;
import gg.drak.opendonut.api.team.ITeam;
import gg.drak.opendonut.api.team.ITeamManager;

OpenDonutAPI api = OpenDonutAPI.get();
if (api == null) {
    // OpenDonut not ready
    return;
}

ITeamManager teams = api.getTeamManager();
ITeam team = teams.getTeamByPlayer(player.getUniqueId());
```

## OpenDonutAPI

| Method | Description |
|--------|-------------|
| `get()` | Current instance or `null` |
| `getTeamManager()` | Team lookups |
| `register(ITeamManager)` | Called by OpenDonut at startup |
| `unregister()` | Clears instance on disable |

## ITeamManager

| Method | Description |
|--------|-------------|
| `getTeam(String teamName)` | Lookup by name |
| `getTeamByPlayer(UUID)` | Player's team |
| `isInTeam(UUID)` | Membership check |
| `getAllTeams()` | All teams |
| `getTeamCount()` | Count |

## ITeam

See `gg.drak.opendonut.api.team.ITeam` for members, name, and related accessors available to integrators.

## Soft-depend

In your `plugin.yml`:

```yaml
softdepend: [OpenDonut]
```

Always null-check `OpenDonutAPI.get()` — the API is only present while OpenDonut is enabled.

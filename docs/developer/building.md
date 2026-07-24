# Building from source

## Requirements

- JDK **21**
- Git
- Network access for Paper/Maven repos

## Build

Windows (PowerShell):

```powershell
.\clean-build.ps1
```

Or Gradle directly:

```powershell
.\gradlew.bat clean build
```

Linux/macOS:

```bash
./gradlew clean build
```

## Outputs

Typical deploy artifacts:

- `deploy/OpenDonut-2.2.jar` — main plugin
- `deploy/OpenDonut-2.2-libs.jar` — libraries plugin

Exact paths depend on the Gradle/copy tasks in `build.gradle` / `clean-build.ps1`.

## Project layout

| Path | Role |
|------|------|
| `src/main/java` | Readable OpenDonut sources + bridges |
| `src/libsPlugin` | OpenDonut-Libs plugin |
| `fromjar/` | Upstream relocated runtime jar |
| `buildSrc/` | Patchers used during build |
| `src/main/resources` | `plugin.yml`, configs, GUIs |

## Notes

- PacketEvents is **compileOnly** — never shaded; install it on the server.
- BukkitOfUtils (BOU) is **compileOnly** (`gg.drak:BukkitOfUtils:1.19.0`) — never shaded; install it on the server.
- HikariCP / Jedis / Mongo / SQLite JDBC / Gson / pool2 / json are **compileOnly** and loaded at runtime via Spigot `libraries:` (see OpenDonut-Libs `plugin.yml`) — never shaded.
- Many legacy gameplay classes ship from the relocated `fromjar` runtime; readable packages add/override features.
- Java toolchain is fixed to 21 in `build.gradle`.

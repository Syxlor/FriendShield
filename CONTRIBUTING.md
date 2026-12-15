# Contributing to FriendShield

Thank you for contributing to **FriendShield** by **Tasfiq** and **SYXLOR STUDIOS**.

> **License Note:** FriendShield is **All Rights Reserved** ([LICENSE](LICENSE)). You may fork this repository on GitHub and submit Pull Requests upstream, but copying, redistributing, or making/using modified builds (for personal or public use) without explicit prior written permission is prohibited.

## Architecture Rules

1. Keep pure domain models, validation, identity resolution, protection decision logic, storage, `.fhprofile` serialization, and UI state/theme logic inside `core/src/main/java/tasfiq/syxlorstudio/friendshield/` with zero Minecraft or Fabric dependencies (Java 17 bytecode compatibility).
2. Keep Minecraft/Fabric hooks, commands, keybinds, screens, Mixins, and rendering inside `adapters/`.
   - Shared client bootstrap and Mod Menu integration live in `adapters/shared-client/`.
   - Shared resources (`fabric.mod.json`, `icon.png`, `en_us.json`) live in `adapters/shared-resources/`.
   - Version-specific API shims live in `adapters/era-*/`.
3. GUI screens, commands, and keybinds must all call the shared application services (`FriendService`, `SettingsService`, `ProfileService`) and `FriendShieldController`. Never duplicate business rules across entrypoints.
4. Keep hot-path attack and render callbacks free of file I/O, JSON parsing, network calls, and full-world entity scans.
5. Keep Mixins narrow, documented in `docs/ARCHITECTURE.md`, and verified against the exact target mappings.
6. Never include Minecraft snapshots or experimental versions in `versions/`.
7. Never commit secrets, API tokens, or personal data.

## Project Layout

- `core/` — Pure Java 17 domain library + JUnit 5 test suite
- `mod/` — Dynamic Fabric Loom module targeting any `-PtargetMc=<version>`
- `adapters/` — Shared client code, shared resources, and per-era version adapters
- `versions/` — Per-release property descriptors (`1.19.1` through `26.4`)
- `scripts/` — Batch build scripts (`build-all.ps1`, `build-all.sh`)
- `releases/` — Local build output directory organized by Minecraft version (`releases/mc-<version>/`)
- `docs/` — Technical documentation

## Running Checks

Ensure Temurin JDK 17, 21, and 25 are installed (or available to Gradle toolchains), with `JAVA_HOME` pointing to JDK 25:

```powershell
# Run core unit tests (Java 17)
.\gradlew.bat :core:test --no-daemon

# Build a specific Minecraft target
.\gradlew.bat :mod:build --no-daemon "-PtargetMc=1.21.11"

# Build all supported Minecraft targets
.\scripts\build-all.ps1
```

On Linux/macOS:

```bash
./gradlew :core:test --no-daemon
./gradlew :mod:build --no-daemon -PtargetMc=1.21.11
./scripts/build-all.sh
```

In Windows PowerShell, always quote `-P` flags containing dots (e.g., `"-PtargetMc=1.21.11"`).

## Pull Requests

- Keep changes focused and well-scoped.
- Ensure `:core:test` passes cleanly.
- If you modify `adapters/shared-client/` or an era adapter, rebuild every Minecraft version using that adapter.
- Update `docs/` when changing user-facing features, commands, settings, or Mixin hooks.

# Testing & Quality Assurance

## Automated Unit Tests

Run the pure Java 17 unit test suite without launching Minecraft:

```powershell
.\gradlew.bat :core:test --no-daemon
```

On Linux/macOS:

```bash
./gradlew :core:test --no-daemon
```

Covered unit test suites (`core/src/test/java/tasfiq/syxlorstudio/friendshield/`):
- `FriendValidatorTest`: UUID dashed/undashed parsing, `#RRGGBB` normalization, username validation, remote/singleplayer/LAN/IPv6 server key normalization, path traversal rejection.
- `IdentityAndProtectionTest`: Authenticated vs offline vs unresolved vs username fallback resolution, all master/global/per-friend switch combinations, non-player/self/enemy behavior, server scope & network alias matching, fail-open behavior on spoofed/unresolved identities.
- `StorageAndMigrationTest`: Atomic saves, bounded rotating backups (`<= 10`), `v0 -> v1` migrations, future schema rejection, backup recovery after corruption, `.corrupt-*` preservation.
- `ProfileSystemTest`: `.fhprofile` encoding/decoding, UUID omission, preview/merge/conflict policies, confirmed replace, recipient independence, rejection of unknown properties, future versions, oversized payloads, and path traversal.
- `FriendServiceTest`: Online promotion of `UNRESOLVED` records preserving user settings, username change alias tracking, removal & undo, duplicate conflict detection, server-scoped offline identity guard, and instant IGN/UUID quick-add.
- `UiControllerAndThemeTest`: `FriendShieldController` UI state transitions, UI Mode (`CUSTOM`/`VANILLA`), accent color validation, and tab-scoped toast isolation.

## Multi-Version Compilation Matrix

Compile and verify all 29 supported Minecraft releases (`1.19.1` through `26.4`) via:

```powershell
.\scripts\build-all.ps1
```

## Live Client Verification Checklist

Automated CI compiles every target JAR and runs `:core:test`, while interactive in-game rendering and multiplayer interactions require verification in a launched Fabric client:

- [ ] Launch client (`.\gradlew.bat :mod:runClient "-PtargetMc=1.21.11"` or via launcher) and confirm initialization without Mixin errors.
- [ ] Press `F8` and run `/fs gui` to verify `Friends`, `Protection`, `Profiles`, and `Settings` tabs, Quick-Add, Custom/Vanilla UI Modes, and Accent Color updates.
- [ ] Test Mod Menu configuration button integration when Mod Menu is installed.
- [ ] Verify melee + piercing stab (`1.21.11+`) + Bow/Crossbow/Trident/Snowball/Egg/Wind Charge launch protection against friends vs enemies.
- [ ] Verify per-friend glow outline and custom name-tag colors render locally without altering server teams.
- [ ] Verify `friends.json` and `settings.json` persist across client restarts.

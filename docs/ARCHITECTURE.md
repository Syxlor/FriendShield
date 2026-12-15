# Architecture

FriendShield is structured as a clean, multi-version Gradle workspace separating pure domain logic from Minecraft/Fabric client adapters.

## Module Layout

| Path | Responsibility |
| :--- | :--- |
| `core/` | Pure Java 17 library (`tasfiq.syxlorstudio.friendshield.*`) with zero Minecraft or Fabric dependencies. Contains domain models, validation, identity resolution, protection rules, atomic JSON storage, `.fhprofile` codec, application services, `UiTheme`, and `FriendShieldController`. |
| `mod/` | Dynamic Fabric Loom build target configured by `versions/<mc>.properties` (`-PtargetMc=<version>`). Embeds `:core` classes and copies local build outputs to `releases/mc-<version>/`. |
| `adapters/shared-client/` | Shared client bootstrap (`FriendShieldApp`, `FriendShieldClient`) and optional Mod Menu integration (`FriendShieldModMenuIntegration`). |
| `adapters/shared-resources/` | Shared `fabric.mod.json`, official mod icon (`assets/friendshield/icon.png`), and localization (`en_us.json`). |
| `adapters/era-*/` | Thin per-era Minecraft/Fabric shims isolating rendering, input, command, keybind, and Mixin API changes across `1.19.1`–`26.4`. |
| `versions/` | Declarative `.properties` descriptors for all 29 stable Minecraft releases. |

## Core Principles

- **Single source of truth:** Commands (`/friendshield`, `/fs`), keybinds, and GUI screens all delegate to `FriendService`, `SettingsService`, `ProfileService`, and `FriendShieldController`.
- **Fail-open identity safety:** Unresolved or ambiguous identities never block combat against unrelated players.
- **Hot-path efficiency:** Attack callbacks, projectile launch checks, and render hooks perform zero file I/O, JSON parsing, or network requests.
- **Narrow Mixins:** Each era keeps Mixins minimal, scoped strictly to client-side glow/name-tag styling and outgoing melee/piercing protection (where Fabric events don't cover them).

## Credits

- **Author:** Tasfiq
- **Mod Development Team:** SYXLOR STUDIOS

# Changelog

All notable changes to **FriendShield** will be documented in this file.

## [1.0.2] - 2026-12-15

### Changed
- **Package refactor:** Migrated all Java packages, Mixin configs, Fabric entrypoints, and Maven coordinates from `dev.friendshield` to `tasfiq.syxlorstudio.friendshield`.
- **License update:** Changed project license from MIT to **All Rights Reserved** ([LICENSE](https://github.com/Syxlor/FriendShield/blob/main/LICENSE)) — allowing GitHub forks and upstream Pull Requests while requiring explicit prior written permission for copying, modifying, redistributing, or using modified builds personally or publicly.

## [1.0.1] - 2026-12-15

### Added
- **Minecraft `26.3` and `26.4` support** (`era-26.3` for SDL3 `InputConstants`/`KeyEvent`/`Blaze3D.openPath`, and `era-26.4` for `GuiPipeline.TEXTURED` and single-argument GUI extraction hooks), bringing total support to **29 stable releases (`1.19.1`–`26.4`)**.
- **GitHub Packages Maven publishing** (`tasfiq.syxlorstudio.friendshield:friendshield-core` and `tasfiq.syxlorstudio.friendshield:friendshield`) via `https://maven.pkg.github.com/Syxlor/FriendShield` and automated workflow publishing.

### Changed
- **Updated official FriendShield logo (`assets/friendshield/icon.png`)** across all 29 version JARs (`1.19.1`–`26.4`).

## [1.0.0] - 2026-12-15

### Added
- **Multi-version Fabric support** covering all 27 stable Minecraft releases from `1.19.1` through `26.2` (`1.19.1`–`1.21.11` and `26.1`–`26.2`).
- **Modular repository architecture** separating pure Java 17 `:core`, dynamic `:mod`, `adapters/` (shared client, shared resources, and per-era API adapters), `versions/` descriptors, and separate `releases/mc-<version>/` output JARs.
- **UI Mode setting (`Custom` / `Vanilla`)** in the Settings tab and via `/fs uimode <custom|vanilla>`. `Custom` preserves the layered dark-slate/navy card design; `Vanilla` switches dialogs, buttons, and backdrop to Minecraft's native vanilla UI style.
- **Customizable Accent Color** for Custom mode (default blue `#38BDF8`) with preset swatches and hex input in Settings and `/fs accent <#RRGGBB>`.
- **Official branding & header logo integration** (`assets/friendshield/icon.png` rendered beside the title in the persistent header bar) credited to **Tasfiq** and **SYXLOR STUDIOS**.
- **Mod Menu compatibility** (`ModMenuApi`) providing an in-game configuration button.
- **Redesigned 4-tab GUI** (`Friends` default, `Protection`, `Profiles`, `Settings`) with:
  - Persistent header bar showing friend count, server context, session trust, `Master Shield` pill toggle, and Close button.
  - Zero-confirmation Quick-Add bar (`Enter` or `+ Add Friend`) by IGN or UUID with silent background verification.
  - Player skin avatars (`16x16`), pill badges, color-coded pill toggle switches, and immediate remove with auto-dismissing `Undo` toast.
  - Symmetric 2-column `Profiles` layout with `Copy JSON`, `Paste JSON`, preview, merge/replace, and `[Open Import/Export Folder]`.
  - No raw OS file paths in the main UI; tab-scoped notifications that never bleed across tabs.
- **Client-side combat protection** for outgoing melee hits (including `1.21.11+` piercing weapon stabs) and supported outgoing projectile launches (Bow, charged Crossbow, Trident, Snowball, Egg, and Wind Charge where available) with optional bounded trajectory prediction.
- **Identity & server scope system** supporting authenticated UUIDs, server-scoped offline-mode UUIDs, constrained server-scoped username fallback, pending unresolved friends, and fail-open uncertainty handling.
- **Full `/friendshield` and `/fs` command parity** plus Minecraft Controls keybinds (`F8` default for Open GUI).
- **Per-friend client-side visuals** (Friend Glow and custom name-tag colors) without modifying server-side teams or scoreboards.
- **Atomic JSON persistence**, rotating backups, schema migrations, corruption recovery, and validated `.fhprofile` import/export.
- **CI workflow** (`.github/workflows/build.yml`) and batch build scripts (`scripts/build-all.ps1`, `scripts/build-all.sh`).

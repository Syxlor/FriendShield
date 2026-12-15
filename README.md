<div align="center">

<img src="adapters/shared-resources/main/assets/friendshield/icon.png" alt="FriendShield Logo" width="128" height="128" />

# FriendShield

**Protect Your Friends. Own the Fight.**

A lightweight, client-side **Fabric** utility mod for Minecraft Java Edition **`1.19.1` – `26.4`** that prevents accidental friendly-fire attacks against configured friends with customizable per-friend visuals, dual-mode UI (**Custom** & **Vanilla**), customizable accent colors, full `/fs` command parity, atomic local persistence, and validated `.fhprofile` sharing.

**Author:** Tasfiq • **Mod Development Team:** [SYXLOR STUDIOS](https://github.com/Syxlor)

[![Modrinth](https://img.shields.io/badge/Modrinth-friendshield-1bd96a?logo=modrinth)](https://modrinth.com/mod/friendshield)
[![License: All Rights Reserved](https://img.shields.io/badge/License-All%20Rights%20Reserved-red.svg)](LICENSE)

</div>

---

## Table of Contents

- [Key Features](#key-features)
- [Technology Stack & Requirements](#technology-stack--requirements)
- [Compatibility & Supported Versions](#compatibility--supported-versions)
- [Installation](#installation)
- [Usage & GUI Overview](#usage--gui-overview)
- [Commands & Keybinds](#commands--keybinds)
- [Configuration & Persistence](#configuration--persistence)
- [Permissions & Security Considerations](#permissions--security-considerations)
- [Project Architecture](#project-architecture)
- [Building from Source & Development](#building-from-source--development)
- [Automated Releases & Modrinth Publishing](#automated-releases--modrinth-publishing)
- [Frequently Asked Questions](#frequently-asked-questions)
- [Contributing, Code of Conduct & Support](#contributing-code-of-conduct--support)
- [Credits & License](#credits--license)

---

## Key Features

- **Outgoing Melee Protection:** Cancels melee attacks (`AttackEntityCallback`) and `1.21.11+` piercing-weapon stabs (`MultiPlayerGameMode.piercingAttack`) against protected friends before outgoing packets are sent.
- **Projectile Launch Protection:** Cancels outgoing launches for **Bow**, **charged Crossbow**, **Trident** (charge ≥ 10 ticks), **Snowball**, **Egg**, and **Wind Charge** *(1.20.5+)* when aimed at or predicted by a bounded 16-step launch-time arc check to strike a protected friend.
- **Fail-Open Identity & Server Scope:** Prefers authenticated Mojang UUIDs (`AUTHENTICATED_UUID`); binds offline-mode UUIDs and constrained username fallbacks to normalized server contexts; leaves pending/unresolved identities fail-open so unrelated combat is never blocked.
- **Per-Friend Client-Side Visuals:** Local Friend Glow outline colors and custom name-tag colors without modifying server teams, scoreboard data, or potion effects.
- **Dual-Mode GUI (`Custom` & `Vanilla`):**
  - **Custom Mode (default):** Dark-slate/navy layered cards (`#121B2B` on `#0B121E`), color-coded pill toggle switches, status badges, `16×16` player skin heads, header branding icon, and a **customizable Accent Color** (`#38BDF8` default blue via preset swatches or hex input).
  - **Vanilla Mode:** Switches buttons, dialogs, and backdrops to Minecraft's native vanilla UI styling.
  - **4 Clean Tabs:** **Friends** *(default tab with zero-confirmation Quick-Add & auto-dismissing Undo toast)*, **Protection**, **Profiles** *(2-column Export/Import with Copy/Paste JSON)*, and **Settings** *(Appearance, Keybinds, Server Network Aliases, Diagnostics)*.
- **Full Command & Keybind Parity:** Every setting and friend action works across `/friendshield`, `/fs`, and Minecraft Controls keybinds (`F8` default for Open GUI).
- **Mod Menu Integration:** Optional `ModMenuApi` support adding a Config button directly in the Mod Menu mod list.
- **Safe Atomic Persistence & `.fhprofile` Sharing:** Atomic temp-file writes, rotating backups, schema migrations, corruption recovery, and strictly validated `.fhprofile` export/import.

---

## Technology Stack & Requirements

- **Language:** Java `17` (`:core`), Java `17` / `21` / `25` per target Minecraft version (`:mod`)
- **Mod Loader:** Fabric Loader (`>=0.18.1`, see per-version descriptor in `versions/<mc>.properties`)
- **Build System:** Gradle multi-project (`net.fabricmc.fabric-loom-remap` for `1.19.1–1.21.11`, `net.fabricmc.fabric-loom` for `26.1–26.4`)
- **Libraries:** `gson:2.11.0`, `slf4j-api:2.0.16`, JUnit 5 `5.11.4` (`:core` test suite)
- **Required Runtime Dependency:** Fabric API matching your Minecraft version
- **Optional Runtime Integration:** [Mod Menu](https://modrinth.com/mod/modmenu)
- **Side:** Client-side only (`"environment": "client"`)

---

## Compatibility & Supported Versions

FriendShield targets **29 stable Minecraft Java Edition releases** from **`1.19.1` through `26.4`** *(no snapshots or experimental releases)*. Prebuilt official JARs are published on [Modrinth](https://modrinth.com/mod/friendshield) and [GitHub Releases](https://github.com/Syxlor/FriendShield/releases); local builds output compiled JARs under `releases/mc-<version>/`.

| Minecraft | Java | Fabric API | Mod Menu *(optional)* | Adapter Era | Loom Plugin |
| :--- | :---: | :--- | :--- | :--- | :--- |
| `26.4` | 25 | `0.169.4+26.4` | `22.0.0-rc.1` | `era-26.4` | `net.fabricmc.fabric-loom` |
| `26.3` | 25 | `0.169.4+26.3` | `21.0.3` | `era-26.3` | `net.fabricmc.fabric-loom` |
| `26.2` | 25 | `0.161.2+26.2` | `20.0.5` | `era-26.2` | `net.fabricmc.fabric-loom` |
| `26.1.2` | 25 | `0.155.5+26.1.2` | `18.1.0-beta.2` | `era-26.1` | `net.fabricmc.fabric-loom` |
| `26.1.1` | 25 | `0.145.4+26.1.1` | `18.1.0-beta.2` | `era-26.1` | `net.fabricmc.fabric-loom` |
| `26.1` | 25 | `0.145.1+26.1` | `18.1.0-beta.2` | `era-26.1` | `net.fabricmc.fabric-loom` |
| `1.21.11` | 21 | `0.141.7+1.21.11` | `17.0.1` | `era-1.21.11` | `net.fabricmc.fabric-loom-remap` |
| `1.21.10` | 21 | `0.138.4+1.21.10` | `16.0.1` | `era-1.21.9-1.21.10` | `net.fabricmc.fabric-loom-remap` |
| `1.21.9` | 21 | `0.134.1+1.21.9` | `16.0.1` | `era-1.21.9-1.21.10` | `net.fabricmc.fabric-loom-remap` |
| `1.21.8` | 21 | `0.136.1+1.21.8` | `15.0.2` | `era-1.21.6-1.21.8` | `net.fabricmc.fabric-loom-remap` |
| `1.21.7` | 21 | `0.129.0+1.21.7` | `15.0.2` | `era-1.21.6-1.21.8` | `net.fabricmc.fabric-loom-remap` |
| `1.21.6` | 21 | `0.128.2+1.21.6` | `15.0.2` | `era-1.21.6-1.21.8` | `net.fabricmc.fabric-loom-remap` |
| `1.21.5` | 21 | `0.128.2+1.21.5` | `14.0.2` | `era-1.21.2-1.21.5` | `net.fabricmc.fabric-loom-remap` |
| `1.21.4` | 21 | `0.119.4+1.21.4` | `13.0.4` | `era-1.21.2-1.21.5` | `net.fabricmc.fabric-loom-remap` |
| `1.21.3` | 21 | `0.114.1+1.21.3` | `12.0.1` | `era-1.21.2-1.21.5` | `net.fabricmc.fabric-loom-remap` |
| `1.21.2` | 21 | `0.106.1+1.21.2` | `12.0.1` | `era-1.21.2-1.21.5` | `net.fabricmc.fabric-loom-remap` |
| `1.21.1` | 21 | `0.116.19+1.21.1` | `11.0.5` | `era-1.21-1.21.1` | `net.fabricmc.fabric-loom-remap` |
| `1.21` | 21 | `0.102.0+1.21` | `11.0.5` | `era-1.21-1.21.1` | `net.fabricmc.fabric-loom-remap` |
| `1.20.6` | 21 | `0.100.8+1.20.6` | `10.0.0` | `era-1.20.5-1.20.6` | `net.fabricmc.fabric-loom-remap` |
| `1.20.5` | 21 | `0.97.8+1.20.5` | `10.0.0` | `era-1.20.5-1.20.6` | `net.fabricmc.fabric-loom-remap` |
| `1.20.4` | 17 | `0.97.3+1.20.4` | `9.2.0` | `era-1.20.2-1.20.4` | `net.fabricmc.fabric-loom-remap` |
| `1.20.3` | 17 | `0.91.1+1.20.3` | `9.0.0` | `era-1.20.2-1.20.4` | `net.fabricmc.fabric-loom-remap` |
| `1.20.2` | 17 | `0.91.6+1.20.2` | `8.0.1` | `era-1.20.2-1.20.4` | `net.fabricmc.fabric-loom-remap` |
| `1.20.1` | 17 | `0.92.13+1.20.1` | `7.2.2` | `era-1.20-1.20.1` | `net.fabricmc.fabric-loom-remap` |
| `1.20` | 17 | `0.83.0+1.20` | `7.0.1` | `era-1.20-1.20.1` | `net.fabricmc.fabric-loom-remap` |
| `1.19.4` | 17 | `0.87.2+1.19.4` | `6.3.1` | `era-1.19.4` | `net.fabricmc.fabric-loom-remap` |
| `1.19.3` | 17 | `0.76.1+1.19.3` | `5.1.0` | `era-1.19.3` | `net.fabricmc.fabric-loom-remap` |
| `1.19.2` | 17 | `0.77.0+1.19.2` | `4.2.0-beta.2` | `era-1.19.1-1.19.2` | `net.fabricmc.fabric-loom-remap` |
| `1.19.1` | 17 | `0.58.5+1.19.1` | `4.0.5` | `era-1.19.1-1.19.2` | `net.fabricmc.fabric-loom-remap` |

---

## Installation

1. Install **Fabric Loader** for your Minecraft version.
2. Download and install the matching **Fabric API** version for your Minecraft version.
3. Download `friendshield-1.0.2+mc<version>.jar` from [Modrinth](https://modrinth.com/mod/friendshield) or [GitHub Releases](https://github.com/Syxlor/FriendShield/releases), and place it inside `.minecraft/mods/`.
4. *(Optional)* Install **Mod Menu** for a quick Settings button in Minecraft's Mods list.
5. Launch Minecraft and press **`F8`** (or run **`/fs gui`**) in-game.

---

## Usage & GUI Overview

- Press **`F8`** or run **`/fs gui`** to open the FriendShield window.
- Add a friend instantly in the **Friends** tab by typing an IGN or UUID, choosing `Global` or `Server`, and pressing **`Enter`** or **`+ Add Friend`**.
- Adjust global combat checks (`Melee Attack Protection`, `Projectile Launch Protection`, `Trajectory Prediction`) and HUD feedback (`Notifications`, `Blocked Attack Actionbar`) in **Protection**.
- Export/import profiles via `.fhprofile` files or clipboard JSON in **Profiles**.
- Switch **UI Mode** (`Custom` / `Vanilla`), customize your **Accent Color**, open **Minecraft Key Binds**, configure **Server Network Aliases**, or open the config folder in **Settings**.

See [docs/GUI.md](docs/GUI.md) and [docs/FEATURES.md](docs/FEATURES.md) for details and scope boundaries.

---

## Commands & Keybinds

All commands work under both **`/friendshield`** and **`/fs`**:

```text
/fs gui                                   Open the FriendShield GUI
/fs status                                Show protection status, friend count, and server key
/fs enable | disable | toggle             Control global Master Shield
/fs protection <on|off|toggle>            Toggle melee attack protection
/fs projectiles <on|off|toggle>           Toggle projectile launch protection
/fs uimode <custom|vanilla>               Switch GUI mode
/fs accent <#RRGGBB>                      Set Custom mode accent color
/fs add <username> [global|server]        Add a friend
/fs remove <friend>                       Remove a friend (/fs undo restores last removal)
/fs friend <name> info|glow|nametag|color Inspect or customize a friend
/fs profile export|preview|import ...     Export, preview, merge, or replace .fhprofile files
```

Default keybinds live under **Options → Controls → Key Binds → FriendShield**:
- **Open FriendShield GUI:** `F8`
- **Toggle Attack Protection:** Unbound *(configurable)*
- **Toggle Master Switch:** Unbound *(configurable)*

Full command syntax is documented in [docs/COMMANDS.md](docs/COMMANDS.md).

---

## Configuration & Persistence

Configuration files live under `.minecraft/config/friendshield/`:
- `friends.json` — Registered friends, identity records, server bindings, and per-friend glow/name-tag settings
- `settings.json` — Protection toggles, `uiMode`, `accentColor`, network aliases, and diagnostic flags
- `exports/` & `imports/` — `.fhprofile` profile directory
- `backups/` — Bounded rotating backups and preserved corrupt files

See [docs/CONFIGURATION.md](docs/CONFIGURATION.md) and [docs/PROFILES.md](docs/PROFILES.md).

---

## Permissions & Security Considerations

- **Client-side only:** Does not require server installation and never modifies server teams, scoreboards, or packets on behalf of other players.
- **No telemetry or external network listeners:** FriendShield performs no automatic update pings or telemetry uploads.
- **Untrusted `.fhprofile` defense:** Strictly validates JSON keys against an allowlist, enforces `1 MiB` size bounds and `2,000` entry limits, and rejects path traversal characters.
- **Fail-open identity guarantees:** Unresolved or offline-spoofed identities never block attacks against unknown players.

See [SECURITY.md](SECURITY.md) for vulnerability reporting instructions.

---

## Project Architecture

```text
FriendShield/
├── core/                         # Pure Java 17 domain library + JUnit 5 tests
├── mod/                          # Dynamic Fabric Loom target (-PtargetMc=<version>)
├── adapters/
│   ├── shared-client/            # Shared client bootstrap & Mod Menu integration
│   ├── shared-resources/         # Shared fabric.mod.json, icon.png, en_us.json
│   └── era-*/                    # Thin per-era Minecraft/Fabric API adapters
├── versions/                     # Per-release .properties descriptors (1.19.1–26.4)
├── scripts/                      # build-all.ps1, build-all.sh, publish_modrinth.py
├── releases/                     # Local build output directory (mc-<version>/)
├── docs/                         # Technical documentation suite
└── .github/                      # CI/CD workflows, issue templates, and PR template
```

See [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) and [docs/VERSION_PORTING.md](docs/VERSION_PORTING.md).

---

## Building from Source & Development

### Prerequisites
- **Temurin JDK 25** (set as `JAVA_HOME` for Gradle so Fabric Loom `1.19.7` supports both obfuscated `1.19.1–1.21.11` and unobfuscated `26.1–26.4` targets)
- **Temurin JDK 21** (for `1.20.5–1.21.11`) and **JDK 17** (for `:core` and `1.19.1–1.20.4`) — resolved automatically via Gradle toolchains

### Commands

```powershell
# Run core unit tests (pure Java 17)
.\gradlew.bat :core:test --no-daemon

# Build a single Minecraft version (outputs to releases/mc-1.21.11/)
.\gradlew.bat :mod:build --no-daemon "-PtargetMc=1.21.11"

# Build all 29 supported Minecraft releases
.\scripts\build-all.ps1
```

On Linux / macOS:

```bash
./gradlew :core:test --no-daemon
./gradlew :mod:build --no-daemon -PtargetMc=1.21.11
./scripts/build-all.sh
```

> **Windows PowerShell note:** Always quote `-P` flags containing dots (e.g., `"-PtargetMc=1.21.11"`).

See [docs/BUILDING.md](docs/BUILDING.md) and [docs/TESTING.md](docs/TESTING.md).

---

## Automated Releases & Modrinth Publishing

This repository includes `.github/workflows/build.yml` (CI build/test on push/PR) and `.github/workflows/release-modrinth.yml` (automated release & Modrinth publishing).

### Where to Paste Your Modrinth API Key (`MODRINTH_TOKEN`)

1. Generate a Personal Access Token on Modrinth (**Account Settings → Personal Access Tokens**) with **`CREATE_VERSION`** scope.
2. In your GitHub repository, open **Settings → Secrets and variables → Actions → New repository secret**.
3. Set **Name** = `MODRINTH_TOKEN` and paste your token as the **Secret**.
4. Trigger **Release and Publish to Modrinth** in GitHub **Actions** (or publish a GitHub Release / push a `v*` tag). All 29 version builds publish to **`https://modrinth.com/mod/friendshield`**, GitHub Releases, and GitHub Packages (`https://maven.pkg.github.com/Syxlor/FriendShield`).

You can also upload built `releases/` JARs directly from your terminal without saving the key to disk:

```powershell
$env:MODRINTH_TOKEN = "your_modrinth_pat"
python .\scripts\publish_modrinth.py --dry-run
python .\scripts\publish_modrinth.py
```

---

## Frequently Asked Questions

- **Does FriendShield stop TNT, End Crystals, Respawn Anchors, or Beds?**  
  No. FriendShield scopes strictly to outgoing melee/piercing hits and supported projectile launches; environmental explosives and incoming hits are explicitly out of scope.
- **Can I use FriendShield on vanilla, Paper, or Velocity servers?**  
  Yes. It is strictly client-side and works without any server-side plugin or mod.
- **Why does FriendShield fail open for offline or unresolved usernames?**  
  To prevent an offline/unverified server player from spoofing a friend's username or causing false-positive combat blocks. See [docs/IDENTITY_AND_SERVER_SCOPE.md](docs/IDENTITY_AND_SERVER_SCOPE.md).

---

## Contributing, Code of Conduct & Support

- **Contributing:** Read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a pull request.
- **Code of Conduct:** All contributors are expected to follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
- **Bug Reports & Feature Requests:** Open an issue using the [GitHub Issue Templates](https://github.com/Syxlor/FriendShield/issues/new/choose).
- **Documentation & Guides:** Visit the [FriendShield Wiki](https://github.com/Syxlor/FriendShield/wiki).
- **Security Issues:** Report privately via [GitHub Security Advisories](https://github.com/Syxlor/FriendShield/security/advisories/new).
- **Troubleshooting:** Check [docs/TROUBLESHOOTING.md](docs/TROUBLESHOOTING.md).

---

## Credits & License

- **Author:** **Tasfiq**
- **Mod Development Team:** **SYXLOR STUDIOS**
- **License:** **All Rights Reserved** — see [LICENSE](LICENSE). Forks and upstream contributions via Pull Requests are welcome; copying, modifying, redistributing, or using modified builds (personally or publicly) without explicit prior written permission is prohibited.

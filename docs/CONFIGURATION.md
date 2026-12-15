# Configuration & Storage

FriendShield stores its configuration inside `<minecraft_dir>/config/friendshield/` using atomic writes, rotating backups, and schema migrations.

## Stored Files

- `friends.json` — Registered friends, identity metadata, server scopes, and per-friend visual settings.
- `settings.json` — Global settings including:
  - `masterEnabled` (`boolean`)
  - `attackProtection` (`boolean`)
  - `projectileProtection` (`boolean`)
  - `trajectoryPrediction` (`boolean`)
  - `notifications` (`boolean`)
  - `blockedAttackActionbar` (`boolean`)
  - `diagnosticNotices` (`boolean`)
  - `uiMode` (`CUSTOM` | `VANILLA`, default `CUSTOM`)
  - `accentColor` (`#RRGGBB`, default `#38BDF8`)
- `imports/` & `exports/` — Local directories for `.fhprofile` profile sharing.

Use the **`[Open Config Folder]`** and **`[Open Import/Export Folder]`** buttons in the GUI instead of hunting for OS paths manually.

## Safety & Recovery

- Writes go to a temporary file and are atomically swapped into place.
- Corrupted JSON triggers backup recovery and logs a clear diagnostic notice rather than crashing the client.
- `.fhprofile` imports are validated against a strict field allowlist (`uiMode`, `accentColor`, `blockedAttackActionbar`, etc.).

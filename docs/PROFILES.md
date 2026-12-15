# Shareable Profiles (`.fhprofile`)

## Overview

Profiles let you share a snapshot of your friends and per-friend settings with others via `.fhprofile` JSON files. Imported profiles become **independent local copies** with no live synchronization or remote link.

## File Locations

- **Exports:** `.minecraft/config/friendshield/exports/*.fhprofile`
- **Imports:** `.minecraft/config/friendshield/imports/*.fhprofile`

## Security & Validation Rules

`ProfileCodec` treats every `.fhprofile` file as untrusted input:
- Enforces a `1 MiB` (`1,048,576` bytes) file size limit and a `2,000` friend entry limit.
- Strictly validates an explicit allowlist of JSON keys; unknown properties are rejected.
- Validates UUIDs, 6-digit `#RRGGBB` colors, usernames (`[A-Za-z0-9_]{1,16}`), display names, and normalized server keys.
- Rejects path traversal (`..`, `/`, `\`, `:`) in filenames.
- Never executes scripts/commands or loads Java classes.
- Validates the entire profile before modifying any local data.

## Merge vs Replace

- **Preview (`/fs profile preview <file>`):** Displays friend count, additions, unchanged records, conflicts, kept-separate entries, and privacy warnings (UUIDs / server addresses included) without modifying local data.
- **Merge (default):** Adds new friends, keeps existing custom local settings on conflict by default (`KEEP_EXISTING`, or `PREFER_INCOMING` via `merge-incoming`), and keeps username collisions with authenticated friends separate.
- **Replace (`--confirm`):** Creates a pre-import backup in `backups/` before atomically replacing the local friend list.

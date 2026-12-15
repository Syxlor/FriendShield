# Identity Resolution & Server Scope

## Layered Identity Strategy

FriendShield distinguishes identity confidence levels explicitly:

1. **`AUTHENTICATED_UUID`**: Obtained when the player has a verified Mojang UUID (UUID v4 in an encrypted/online session). Matches globally across servers unless the friend's scope is `SERVER_ONLY`.
2. **`OFFLINE_UUID`**: Deterministic UUID v3 (`OfflinePlayer:<name>`). Because offline/cracked servers do not prove global ownership, offline UUIDs are bound to the server key where observed and default to `SERVER_ONLY`. They cannot be promoted to `GLOBAL`.
3. **`USERNAME_FALLBACK`**: Explicitly server-scoped username matching, used only on bound servers when no UUID is available.
4. **`UNRESOLVED`**: Added while the target player was offline. **Never blocks attacks** until the player is encountered and resolved, preventing accidental protection of unrelated players.

## Fail-Open Policy

- If an observed player has an offline UUID on a cracked server with the same username as an `AUTHENTICATED_UUID` friend, FriendShield **allows the attack** (`IDENTITY_UNRESOLVED`).
- If multiple active records match ambiguously, FriendShield **allows the attack** (`IDENTITY_AMBIGUOUS`).

## Server Key Normalization

- Remote servers normalize case, whitespace, trailing DNS dots, IPv6 brackets, and default port `25565` (e.g., `PLAY.EXAMPLE.NET.` -> `remote:play.example.net:25565`).
- Singleplayer worlds normalize as `singleplayer:<world_name>`.
- Published LAN worlds normalize as `lan:<port>`.
- Multi-address proxy networks can be linked manually using **Network Aliases** (`Settings` tab or `/fs server alias add <label> <addr1> <addr2>`).

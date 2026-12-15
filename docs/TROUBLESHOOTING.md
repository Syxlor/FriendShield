# Troubleshooting

## Mod does not open when pressing `F8`
- Check **Options → Controls → Key Binds → FriendShield** to verify `Open FriendShield GUI` is not rebound or conflicting with another mod.
- You can always open the screen via chat command `/fs gui` or `/friendshield gui`.

## A friend is not being protected
1. Run `/fs status` and confirm `Master=ON` and `Melee=ON` (or `Projectiles=ON`).
2. Run `/fs friend <name> info` to inspect their identity and scope:
   - If `Identity=UNRESOLVED`, FriendShield intentionally fails open until the player is seen online with a verifiable UUID.
   - If `Scope=SERVER_ONLY`, verify the current server key shown in `/fs status` matches one of their `Bindings` (or configure a Network Alias if the server uses multiple proxy hostnames).
   - Confirm `prot=ON` for that specific friend.

## Corrupt `settings.json` or `friends.json`
- FriendShield automatically preserves the corrupt file under `config/friendshield/backups/*.corrupt-*` and restores the newest valid backup.
- Inspect `logs/latest.log` for `FriendShield/Storage` messages if recovery fell back to defaults.

## Profile import rejected
- Place `.fhprofile` files inside `.minecraft/config/friendshield/imports/`.
- Ensure the file is valid UTF-8 JSON under `1 MiB`, has `formatVersion: 1` (or `0`), `modId: "friendshield"`, and contains no unknown fields or path characters.

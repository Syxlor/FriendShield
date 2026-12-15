# Commands Reference

All commands are registered client-side under both **`/friendshield`** and **`/fs`**.

## General & Protection Toggles

| Command | Description |
| :--- | :--- |
| `/fs` or `/fs status` | Show Master Shield, Melee, Projectiles, Friend count, and current Server context |
| `/fs gui` | Open the FriendShield GUI |
| `/fs help` | Display available commands and usage |
| `/fs keybinds` | List configured FriendShield keybinds |
| `/fs enable` / `/fs disable` / `/fs toggle` | Enable, disable, or toggle the global Master Shield |
| `/fs protection <on\|off\|toggle>` | Control outgoing melee attack protection |
| `/fs projectiles <on\|off\|toggle>` | Control outgoing projectile launch protection |
| `/fs trajectory <on\|off\|toggle>` | Control bounded launch-time trajectory estimation |
| `/fs notifications <on\|off\|toggle>` | Control blocked-attack chat/toast notifications |
| `/fs actionbar <on\|off\|toggle>` | Control blocked-attack actionbar feedback |
| `/fs diagnostics <on\|off\|toggle>` | Control storage/recovery diagnostic notices |
| `/fs uimode <custom\|vanilla>` | Switch GUI mode between `Custom` and `Vanilla` |
| `/fs accent <#RRGGBB>` | Set Custom mode accent color (e.g. `#38BDF8`) |

## Managing Friends

| Command | Description |
| :--- | :--- |
| `/fs add <username> [global\|server]` | Add a friend (defaults to `global`; offline-mode UUIDs stay server-scoped) |
| `/fs remove <friend>` | Remove a friend |
| `/fs undo` | Undo the most recent removal |
| `/fs list [filter] [page]` | List registered friends with pagination |
| `/fs friend <friend> info` | Inspect identity confidence, UUID, aliases, bindings, and settings |
| `/fs friend <friend> protection <on\|off\|toggle>` | Toggle protection for one friend |
| `/fs friend <friend> glow <on\|off\|toggle>` | Toggle client-side Friend Glow |
| `/fs friend <friend> nametag <on\|off\|toggle>` | Toggle custom name-tag coloring |
| `/fs friend <friend> color <#RRGGBB>` | Set per-friend glow and name-tag color |
| `/fs friend <friend> scope <global\|server>` | Change scope between `GLOBAL` and `SERVER_ONLY` |
| `/fs friend <friend> server <add-current\|add <binding>\|remove <binding>>` | Manage bound server addresses |

## Network Aliases & Profiles

| Command | Description |
| :--- | :--- |
| `/fs server alias add <label> <addr1> <addr2>` | Link multi-address proxy hostnames into one alias group |
| `/fs server alias remove <id>` | Remove a configured network alias |
| `/fs profile list` | List `.fhprofile` files in `imports/` and `exports/` |
| `/fs profile export <name>` | Export all friends to `exports/<name>.fhprofile` |
| `/fs profile preview <file>` | Preview changes and privacy warnings before importing |
| `/fs profile import <file> merge` | Merge profile keeping local settings on conflict |
| `/fs profile import <file> merge-incoming` | Merge profile preferring incoming settings on conflict |
| `/fs profile import <file> replace --confirm` | Create backup and replace all friends with profile |

See also [GUI Guide](GUI.md) and [Configuration & Storage](CONFIGURATION.md).

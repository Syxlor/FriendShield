# FriendShield GUI Guide

Open the GUI anytime in-game with **`F8`** (configurable in Minecraft Controls) or **`/fs gui`**.

## Persistent Top Header Bar

Visible on every tab:
- **Left:** Official **FriendShield** logo (`16×16`), title, and compact status badge showing friend count, server context, and session trust.
- **Right:** Global **`Master Shield`** pill toggle and **`Done` / `✕`** close button.

## UI Mode (`Custom` / `Vanilla`)

In the **Settings** tab (or via `/fs uimode <custom|vanilla>`):
- **`Custom` (default):** Sleek layered dark-slate/navy card aesthetic (`#121B2B` cards on `#0B121E` container), pill toggle switches, status badges, and crisp borders.
- **`Vanilla`:** Switches dialogs, buttons, and backdrops to Minecraft's native vanilla UI style.

## Accent Color

In **`Custom`** mode, choose an accent color directly from the **Settings** tab (preset swatches or hex input, default `#38BDF8` blue) or run `/fs accent <#RRGGBB>`. The chosen color applies consistently across borders, primary buttons, active tabs, and highlights.

## 4 Consolidated Tabs

1. **`Friends`** *(default landing tab)*
   - Zero-confirmation Quick-Add bar (`[IGN or UUID]` + `[Global / Server-Only]` + `[+ Add Friend]`; press `Enter` or click to add immediately).
   - Search & filter toolbar with `Undo`.
   - Clean row cards with `16×16` player skin heads, pill badges (`Verified`, `Global`/`Server`), protection toggle, settings button, and immediate `Remove` with an auto-dismissing `Undo` toast.
2. **`Protection`**
   - Melee Attack Protection (includes `1.21.11+` piercing stab), Projectile Launch Protection, indented Trajectory Prediction (dimmed when Projectile Launch Protection is OFF).
   - Feedback & HUD switches (`Notifications`, `Blocked Attack Actionbar`).
   - Concise footer note summarizing out-of-scope mechanics.
3. **`Profiles`**
   - Symmetric 2-column layout: **Export Profile** (`.fhprofile` + `Copy JSON`) and **Import Profile** (dropdown + `Paste JSON` + `Merge` / `Replace All` + `Keep Local` + `Preview` + `Apply Import`).
   - Bottom bar with `Last export` and `[Open Import/Export Folder]` (no raw OS paths cluttering the UI).
4. **`Settings`**
   - Appearance card: **UI Mode (`Custom` / `Vanilla`)** and **Accent Color**.
   - Keybinds & Commands card with `[Open Minecraft Key Binds...]` and `/friendshield` or `/fs` hint.
   - Server Network Aliases card for grouping proxy addresses.
   - System & Diagnostics card (`Diagnostic Notices` + `[Open Config Folder]`).

All notifications and toasts are strictly scoped to their owning tab and never bleed across tab switches.

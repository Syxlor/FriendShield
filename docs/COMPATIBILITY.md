# Compatibility

## Supported Platforms

- **Minecraft Java Edition:** `1.19.1` through `26.4` (29 stable releases; no snapshots or experimental builds)
- **Mod Loader:** Fabric Loader (`>=0.18.1` depending on target)
- **Required Dependency:** Fabric API matching the Minecraft version
- **Side:** Client-side only (`"environment": "client"`) — safe to use on vanilla, Spigot, Paper, Velocity, or Fabric servers without installing the mod server-side

## Mod Compatibility

- **Mod Menu** — Optional soft dependency via `ModMenuApi` (`adapters/shared-client/client/java/tasfiq/syxlorstudio/friendshield/client/compat/FriendShieldModMenuIntegration.java`). Adds a Config button in the Mods screen.
- **Sodium / Lithium / Iris / EntityCulling / ImmediatelyFast** — FriendShield avoids invasive global rendering patches and keeps Mixins narrow to entity glow/name-tag hooks and outgoing melee/piercing checks.
- **Lunar Client / Custom Launchers** — Uses standard Fabric APIs and avoids modifying launcher internals.

## Known Scope Boundaries

FriendShield protects **outgoing** client-initiated actions only:
- Melee attacks (including `1.21.11+` piercing weapon stabs)
- Supported projectile launches (Bow, charged Crossbow, Trident, Snowball, Egg, Wind Charge where present in the target Minecraft version)

It does **not** alter server-side teams, scoreboards, incoming damage, TNT, End Crystals, beds, respawn anchors, or post-launch friend movement.

## Adapter Era Overview

| Era | Minecraft Versions | Notable API Differences |
| :--- | :--- | :--- |
| `era-26.4` | `26.4` | Unobfuscated; `GuiPipeline.TEXTURED`, single-arg `extractBackground`/`extractRenderState`/`extractContents` |
| `era-26.3` | `26.3` | Unobfuscated; SDL3 `InputConstants.Type.KEYBOARD`, `KeyEvent.isConfirmation()`, `Blaze3D.openPath()` |
| `era-26.2` | `26.2` | Unobfuscated; `minecraft.gui.screen()/setScreen()`, `GuiGraphicsExtractor`, `ClientCommands`, `KeyMappingHelper` |
| `era-26.1` | `26.1`, `26.1.1`, `26.1.2` | Unobfuscated; `minecraft.screen/setScreen()`, `GuiGraphicsExtractor` |
| `era-1.21.11` | `1.21.11` | `Identifier`, `net.minecraft.util.Util`, `PiercingWeapon`, `renderOutline` |
| `era-1.21.9-1.21.10` | `1.21.9`, `1.21.10` | `AvatarRenderer`, `KeyMapping.Category`, custom outline helper |
| `era-1.21.6-1.21.8` | `1.21.6`–`1.21.8` | `PlayerRenderer`/`PlayerRenderState`, `MinecraftGlowMixin` + `EntityGlowMixin`, `RenderPipelines.GUI_TEXTURED` |
| `era-1.21.2-1.21.5` | `1.21.2`–`1.21.5` | `RenderType::guiTextured`, `PlayerRenderState` |
| `era-1.21-1.21.1` | `1.21`, `1.21.1` | No `EntityRenderState`; `InteractionResultHolder` on `UseItemCallback` |
| `era-1.20.5-1.20.6` | `1.20.5`, `1.20.6` | `screens.controls.KeyBindsScreen`, `Util.getPlatform().openFile` |
| `era-1.20.2-1.20.4` | `1.20.2`–`1.20.4` | No `WindChargeItem`, 5-param `renderNameTag` |
| `era-1.20-1.20.1` | `1.20`, `1.20.1` | 1-arg `renderBackground(GuiGraphics)`, `getSkinLocation()` |
| `era-1.19.4` | `1.19.4` | `PoseStack`, `GuiComponent`, `AbstractButton.renderWidget` |
| `era-1.19.3` | `1.19.3` | `PoseStack`, `GuiComponent`, `AbstractButton.renderButton` |
| `era-1.19.1-1.19.2` | `1.19.1`, `1.19.2` | Legacy `new Button(...)` constructor |

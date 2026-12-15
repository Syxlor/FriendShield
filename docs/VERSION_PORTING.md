# Version Porting Strategy

FriendShield isolates version-independent domain logic from version-specific Minecraft/Fabric API differences.

## Reusable Core (`core/`)

`core/` is a pure Java 17 library with zero Minecraft or Fabric dependencies:
- `tasfiq.syxlorstudio.friendshield.model`
- `tasfiq.syxlorstudio.friendshield.validation`
- `tasfiq.syxlorstudio.friendshield.core`
- `tasfiq.syxlorstudio.friendshield.storage`
- `tasfiq.syxlorstudio.friendshield.profile`
- `tasfiq.syxlorstudio.friendshield.service`
- `tasfiq.syxlorstudio.friendshield.ui` (`UiTheme`, `FriendShieldController`)

`:mod` embeds compiled `:core` classes directly into every release JAR.

## Shared Client & Version Descriptors (`adapters/shared-*` & `versions/`)

- `versions/<mc>.properties` declares `minecraft_version`, `fabric_api_version`, `modmenu_version`, `java_version`, `loom_plugin` (`net.fabricmc.fabric-loom-remap` for obfuscated `<=1.21.11` or `net.fabricmc.fabric-loom` for unobfuscated `26.1+`), `adapter_era`, `mc_dep_range`, and `loader_min_version`.
- `adapters/shared-client/` holds `FriendShieldApp`, `FriendShieldClient`, and `FriendShieldModMenuIntegration`.
- `adapters/shared-resources/` holds shared `fabric.mod.json`, `icon.png`, and `en_us.json`.

## Per-Era Adapters (`adapters/era-*/`)

When adding support for a new stable Minecraft release, reuse the matching `era-*` adapter if APIs are unchanged, or create a new `era-<version>` directory adjusting only:
- `ClientProtectionAdapter` & `MultiPlayerGameModeMixin` (attack, piercing weapon, item-release signatures, `UseItemCallback` return types)
- `FriendVisualResolver` & renderer Mixins (`AvatarRenderer`/`PlayerRenderer`, `EntityRenderState`, `MinecraftGlowMixin`/`EntityGlowMixin`)
- `FriendShieldKeybinds` (`KeyMappingHelper` vs `KeyBindingHelper`, category type)
- `FriendShieldCommands` (`ClientCommands` vs `ClientCommandManager`)
- `FriendShieldScreen` & `UiWidgets` (`GuiGraphicsExtractor` / `GuiGraphics` / `PoseStack`, screen/button APIs)

Never ship a JAR for an untested or snapshot Minecraft version.

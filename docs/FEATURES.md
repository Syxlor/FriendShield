# Features & Explicit Limitations

## Implemented Features

### 1. Outgoing Melee Protection
- Standard melee attacks are intercepted via Fabric's `AttackEntityCallback` inside `MultiPlayerGameMode.attack` before `ServerboundInteractPacket` is sent.
- Minecraft `1.21.11` `PiercingWeapon` stab attacks are intercepted at `MultiPlayerGameMode.piercingAttack` before `ServerboundPlayerActionPacket.Action.STAB` is sent.
- Enemies, non-player entities, self, and unresolved/ambiguous identities are allowed without interference.

### 2. Supported Outgoing Projectile Launch Protection

| Projectile Pathway | Intercept Hook | Check Method | Status |
|---|---|---|---|
| Bow (`BowItem`) | `MultiPlayerGameModeMixin.releaseUsingItem` | Direct aim + optional 16-step launch arc | Implemented |
| Trident (`TridentItem`, charge >= 10 ticks) | `MultiPlayerGameModeMixin.releaseUsingItem` | Direct aim + optional 16-step launch arc | Implemented |
| Charged Crossbow (`CrossbowItem.isCharged`) | Fabric `UseItemCallback` | Direct aim + optional 16-step launch arc | Implemented |
| Snowball (`SnowballItem`) | Fabric `UseItemCallback` | Direct aim + optional 16-step launch arc | Implemented |
| Egg (`EggItem`) | Fabric `UseItemCallback` | Direct aim + optional 16-step launch arc | Implemented |
| Wind Charge (`WindChargeItem`) | Fabric `UseItemCallback` | Direct aim + optional 16-step launch arc | Implemented |
| Ender Pearls & Splash/Lingering Potions | Not blocked | Intentionally allowed (utility/healing) | Out of scope |

**Honest projectile limitation:** Client-side launch checks cannot stop a friend from walking into an already-launched projectile, nor account for server-side tick latency after release.

### 3. Per-Friend Client-Side Visuals
- Friend Glow sets a friend's configured ARGB highlight color locally (via `EntityRenderState` on modern eras or client glow hooks on earlier eras).
- Custom Name Tag recolors friend name tags locally while preserving vanilla visibility/discrete/range rules.
- Never mutates server scoreboard teams, entity flags, or potion effects.

### 4. Explicitly Out of Scope
- Server-side friendly-fire enforcement.
- Incoming damage from other players.
- Explosions, TNT, end crystals, respawn anchors, beds, fire, fall damage, or environmental AoE damage.
- Cloud sync or automatic background friend discovery.

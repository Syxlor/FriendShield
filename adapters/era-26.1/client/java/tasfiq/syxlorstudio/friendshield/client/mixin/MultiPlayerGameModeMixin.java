package tasfiq.syxlorstudio.friendshield.client.mixin;

import tasfiq.syxlorstudio.friendshield.client.FriendShieldApp;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.component.PiercingWeapon;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Narrow client-only Mixin for outgoing actions lacking a cancellable Fabric API callback:
 * 1) 1.21.11 piercingWeapon stab dispatch (before STAB packet is sent)
 * 2) Charge-release projectile launch (bow/trident release before RELEASE_USE_ITEM packet is sent)
 */
@Mixin(MultiPlayerGameMode.class)
public abstract class MultiPlayerGameModeMixin {
    @Shadow
    @Final
    private Minecraft minecraft;

    @Inject(method = "piercingAttack", at = @At("HEAD"), cancellable = true)
    private void friendshield$onPiercingAttack(PiercingWeapon weapon, CallbackInfo ci) {
        if (minecraft.player != null && FriendShieldApp.get().protection().shouldBlockPiercingAttack(minecraft.player)) {
            ci.cancel();
        }
    }

    @Inject(method = "releaseUsingItem", at = @At("HEAD"), cancellable = true)
    private void friendshield$onReleaseUsingItem(Player player, CallbackInfo ci) {
        if (FriendShieldApp.get().protection().shouldBlockReleaseProjectile(player)) {
            ci.cancel();
        }
    }
}

package tasfiq.syxlorstudio.friendshield.client.mixin;

import tasfiq.syxlorstudio.friendshield.client.render.FriendVisualResolver;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
public abstract class EntityGlowMixin {
    @Inject(method = "getTeamColor", at = @At("HEAD"), cancellable = true)
    private void friendshield$getTeamColor(CallbackInfoReturnable<Integer> cir) {
        Entity self = (Entity) (Object) this;
        int rgb = FriendVisualResolver.resolveFriendGlowRgb(self);
        if (rgb >= 0) {
            cir.setReturnValue(rgb);
        }
    }
}
package tasfiq.syxlorstudio.friendshield.client.mixin;

import tasfiq.syxlorstudio.friendshield.client.render.FriendVisualResolver;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftGlowMixin {
    @Inject(method = "shouldEntityAppearGlowing", at = @At("HEAD"), cancellable = true)
    private void friendshield$shouldAppearGlowing(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        if (FriendVisualResolver.shouldFriendGlow(entity)) {
            cir.setReturnValue(true);
        }
    }
}
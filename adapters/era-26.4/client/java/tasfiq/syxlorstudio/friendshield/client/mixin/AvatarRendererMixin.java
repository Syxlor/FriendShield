package tasfiq.syxlorstudio.friendshield.client.mixin;

import tasfiq.syxlorstudio.friendshield.client.render.FriendVisualResolver;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies per-friend client-side outline glow and name-tag color during 1.21.11 render state extraction.
 */
@Mixin(AvatarRenderer.class)
public abstract class AvatarRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/world/entity/Avatar;Lnet/minecraft/client/renderer/entity/state/AvatarRenderState;F)V",
            at = @At("TAIL")
    )
    private void friendshield$afterExtractRenderState(Avatar entity, AvatarRenderState state, float partialTick, CallbackInfo ci) {
        FriendVisualResolver.applyVisuals(entity, state);
    }
}

package tasfiq.syxlorstudio.friendshield.client.mixin;

import tasfiq.syxlorstudio.friendshield.client.render.FriendVisualResolver;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Applies per-friend client-side outline glow and name-tag color during PlayerRenderer state extraction (1.21.2-1.21.8).
 */
@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @Inject(
            method = "extractRenderState(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/client/renderer/entity/state/PlayerRenderState;F)V",
            at = @At("TAIL")
    )
    private void friendshield$afterExtractRenderState(AbstractClientPlayer entity, PlayerRenderState state, float partialTick, CallbackInfo ci) {
        FriendVisualResolver.applyVisuals(entity, state);
    }
}
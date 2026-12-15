package tasfiq.syxlorstudio.friendshield.client.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import tasfiq.syxlorstudio.friendshield.client.render.FriendVisualResolver;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.network.chat.Component;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PlayerRenderer.class)
public abstract class PlayerRendererMixin {
    @ModifyVariable(
            method = "renderNameTag(Lnet/minecraft/client/player/AbstractClientPlayer;Lnet/minecraft/network/chat/Component;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;IF)V",
            at = @At("HEAD"),
            argsOnly = true
    )
    private Component friendshield$recolorNameTag(
            Component original,
            AbstractClientPlayer player,
            Component ignored,
            PoseStack poseStack,
            MultiBufferSource buffer,
            int packedLight,
            float partialTick
    ) {
        return FriendVisualResolver.recolorNameTag(player, original);
    }
}
package tasfiq.syxlorstudio.friendshield.client.render;

import tasfiq.syxlorstudio.friendshield.client.FriendShieldApp;
import tasfiq.syxlorstudio.friendshield.client.server.ClientServerContextResolver;
import tasfiq.syxlorstudio.friendshield.core.FriendIndex;
import tasfiq.syxlorstudio.friendshield.core.IdentityMatchResult;
import tasfiq.syxlorstudio.friendshield.core.IdentityResolver;
import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Avatar;
import net.minecraft.world.entity.player.Player;

/**
 * Pure read-only visual adapter for per-friend client-side glow and custom name-tag colors.
 * Performs no disk I/O, no network calls, and no server-side scoreboard/entity mutations.
 */
public final class FriendVisualResolver {
    private FriendVisualResolver() {
    }

    public static void applyVisuals(Avatar entity, AvatarRenderState state) {
        if (!(entity instanceof Player player)) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player.getUUID().equals(mc.player.getUUID())) {
            return;
        }

        FriendShieldApp app = FriendShieldApp.get();
        GlobalSettings settings = app.settings().snapshot();
        if (!settings.masterEnabled()) {
            return;
        }

        ServerContext ctx = app.friends().currentServerContext();
        FriendIndex index = app.friends().getIndexSnapshot();
        ObservedPlayer observed = ClientServerContextResolver.fromPlayer(player, ctx.onlineModeLikely());
        IdentityMatchResult match = IdentityResolver.resolve(index, observed, ctx);
        if (match.status() != IdentityMatchResult.Status.MATCHED || match.matchedFriend() == null) {
            return;
        }

        FriendRecord friend = match.matchedFriend();
        if (!friend.scope().matches(ctx.effectiveBindingKeys())) {
            return;
        }

        if (friend.settings().glowEnabled()) {
            state.outlineColor = friend.settings().argb();
        }
        if (friend.settings().nameTagEnabled() && state.nameTag != null) {
            int rgb = friend.settings().rgb();
            state.nameTag = Component.empty()
                    .append(state.nameTag)
                    .withStyle(style -> style.withColor(rgb));
        }
    }
}

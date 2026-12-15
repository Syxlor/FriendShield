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
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.state.PlayerRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * Pure read-only visual adapter for per-friend client-side glow and custom name-tag colors (1.21.2-1.21.8).
 */
public final class FriendVisualResolver {
    private FriendVisualResolver() {
    }

    public static void applyVisuals(AbstractClientPlayer player, PlayerRenderState state) {
        FriendRecord friend = resolveMatchedFriend(player);
        if (friend == null) {
            return;
        }
        if (friend.settings().nameTagEnabled() && state.nameTag != null) {
            int rgb = friend.settings().rgb();
            state.nameTag = Component.empty()
                    .append(state.nameTag)
                    .withStyle(style -> style.withColor(rgb));
        }
    }

    public static boolean shouldFriendGlow(Entity entity) {
        FriendRecord friend = resolveMatchedFriend(entity);
        return friend != null && friend.settings().glowEnabled();
    }

    public static int resolveFriendGlowRgb(Entity entity) {
        if (!(entity instanceof Player)) {
            return -1;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || entity.level() != mc.level) {
            return -1;
        }
        FriendRecord friend = resolveMatchedFriend(entity);
        if (friend != null && friend.settings().glowEnabled()) {
            return friend.settings().rgb();
        }
        return -1;
    }

    private static FriendRecord resolveMatchedFriend(Entity entity) {
        if (!(entity instanceof Player player)) {
            return null;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && player.getUUID().equals(mc.player.getUUID())) {
            return null;
        }
        FriendShieldApp app = FriendShieldApp.get();
        GlobalSettings settings = app.settings().snapshot();
        if (!settings.masterEnabled()) {
            return null;
        }
        ServerContext ctx = app.friends().currentServerContext();
        FriendIndex index = app.friends().getIndexSnapshot();
        ObservedPlayer observed = ClientServerContextResolver.fromPlayer(player, ctx.onlineModeLikely());
        IdentityMatchResult match = IdentityResolver.resolve(index, observed, ctx);
        if (match.status() != IdentityMatchResult.Status.MATCHED || match.matchedFriend() == null) {
            return null;
        }
        FriendRecord friend = match.matchedFriend();
        return friend.scope().matches(ctx.effectiveBindingKeys()) ? friend : null;
    }
}
package tasfiq.syxlorstudio.friendshield.client.server;

import com.mojang.authlib.GameProfile;
import tasfiq.syxlorstudio.friendshield.client.FriendShieldApp;
import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientEntityEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.resources.ResourceLocation;

import java.util.UUID;

/**
 * Bridges Minecraft client connection, server address, and player profile events to {@link tasfiq.syxlorstudio.friendshield.service.FriendService}.
 */
public final class ClientServerContextResolver {
    private ClientServerContextResolver() {
    }

    public static void registerEvents() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            refreshServerContext(client);
            FriendShieldApp app = FriendShieldApp.get();
            app.notifications().clearThrottleState();
            notifyStartupDiagnostics(app);
            // Inspect currently visible tab-list entries on join once
            if (handler != null) {
                ServerContext ctx = app.friends().currentServerContext();
                for (PlayerInfo info : handler.getOnlinePlayers()) {
                    ObservedPlayer observed = fromPlayerInfo(info, ctx.onlineModeLikely());
                    if (observed != null) {
                        app.friends().onObservedPlayer(observed, ctx);
                    }
                }
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            FriendShieldApp app = FriendShieldApp.get();
            app.friends().clearServerContext();
            app.notifications().clearThrottleState();
        });

        ClientEntityEvents.ENTITY_LOAD.register((entity, world) -> {
            if (entity instanceof Player player) {
                FriendShieldApp app = FriendShieldApp.get();
                ServerContext ctx = app.friends().currentServerContext();
                ObservedPlayer observed = fromPlayer(player, ctx.onlineModeLikely());
                if (observed != null) {
                    app.friends().onObservedPlayer(observed, ctx);
                }
            }
        });
    }

    public static void refreshServerContext(Minecraft client) {
        FriendShieldApp app = FriendShieldApp.get();
        if (client == null || client.getConnection() == null) {
            app.friends().clearServerContext();
            return;
        }

        if (client.hasSingleplayerServer() && client.getSingleplayerServer() != null) {
            IntegratedServer integrated = client.getSingleplayerServer();
            String levelName = integrated.getWorldData().getLevelName();
            if (integrated.isPublished() && integrated.getPort() > 0) {
                String lanKey = "lan:" + integrated.getPort();
                app.friends().updateServerContext(ServerContext.Mode.LAN, lanKey, levelName + " (LAN)", integrated.usesAuthentication());
            } else {
                String spKey = "singleplayer:" + (levelName == null || levelName.isBlank() ? "local_world" : levelName);
                app.friends().updateServerContext(ServerContext.Mode.SINGLEPLAYER, spKey, levelName, true);
            }
            return;
        }

        ServerData serverData = client.getCurrentServer();
        ClientPacketListener conn = client.getConnection();
        boolean encrypted = conn != null && conn.getConnection() != null && conn.getConnection().isEncrypted();
        if (serverData != null && serverData.ip != null && !serverData.ip.isBlank()) {
            try {
                String normalized = FriendValidator.normalizeServerKey(serverData.ip);
                String label = (serverData.name == null || serverData.name.isBlank()) ? serverData.ip : serverData.name;
                app.friends().updateServerContext(ServerContext.Mode.REMOTE, normalized, label, encrypted);
                return;
            } catch (IllegalArgumentException ignored) {
                // Fall through if server IP string is malformed
            }
        }
        app.friends().clearServerContext();
    }

    public static ObservedPlayer findOnlinePlayer(Minecraft client, String usernameOrUuid) {
        if (client == null || client.getConnection() == null || usernameOrUuid == null || usernameOrUuid.isBlank()) {
            return null;
        }
        String trimmed = usernameOrUuid.trim();
        PlayerInfo info = null;
        try {
            UUID uuid = FriendValidator.parseUuid(trimmed);
            info = client.getConnection().getPlayerInfo(uuid);
        } catch (IllegalArgumentException ignored) {
            info = findPlayerInfoIgnoreCase(client.getConnection(), trimmed);
        }
        if (info == null) {
            return null;
        }
        boolean onlineMode = FriendShieldApp.get().friends().currentServerContext().onlineModeLikely();
        return fromPlayerInfo(info, onlineMode);
    }

    public static ResourceLocation resolvePlayerSkin(Minecraft client, FriendRecord friend) {
        if (client != null && client.getConnection() != null && friend != null) {
            PlayerInfo info = null;
            if (friend.identity().uuid() != null) {
                info = client.getConnection().getPlayerInfo(friend.identity().uuid());
            }
            if (info == null) {
                info = findPlayerInfoIgnoreCase(client.getConnection(), friend.identity().primaryUsername());
            }
            if (info != null) {
                return info.getSkinLocation();
            }
        }
        if (friend != null && friend.identity().uuid() != null) {
            return DefaultPlayerSkin.getDefaultSkin(friend.identity().uuid());
        }
        return DefaultPlayerSkin.getDefaultSkin();
    }

    public static ObservedPlayer fromPlayer(Player player, boolean serverOnlineModeLikely) {
        if (player == null) {
            return null;
        }
        GameProfile profile = player.getGameProfile();
        if (profile != null) {
            return ObservedPlayer.fromMinecraftProfile(profile.getId(), profile.getName(), serverOnlineModeLikely);
        }
        return ObservedPlayer.fromMinecraftProfile(player.getUUID(), player.getScoreboardName(), serverOnlineModeLikely);
    }

    public static ObservedPlayer fromPlayerInfo(PlayerInfo info, boolean serverOnlineModeLikely) {
        if (info == null || info.getProfile() == null) {
            return null;
        }
        GameProfile profile = info.getProfile();
        return ObservedPlayer.fromMinecraftProfile(profile.getId(), profile.getName(), serverOnlineModeLikely);
    }

    private static void notifyStartupDiagnostics(FriendShieldApp app) {
        String settingsDiag = app.settings().lastLoadDiagnostic();
        if (settingsDiag != null && !settingsDiag.isBlank()) {
            app.notifications().sendChatNotice(settingsDiag);
        }
        String friendsDiag = app.friends().lastLoadDiagnostic();
        if (friendsDiag != null && !friendsDiag.isBlank()) {
            app.notifications().sendChatNotice(friendsDiag);
        }
    }

    private static PlayerInfo findPlayerInfoIgnoreCase(ClientPacketListener conn, String username) {
        if (conn == null || username == null) {
            return null;
        }
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            if (info.getProfile() != null && username.equalsIgnoreCase(info.getProfile().getName())) {
                return info;
            }
        }
        return null;
    }
}
package tasfiq.syxlorstudio.friendshield.client;

import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.client.command.FriendShieldCommands;
import tasfiq.syxlorstudio.friendshield.client.input.FriendShieldKeybinds;
import tasfiq.syxlorstudio.friendshield.client.server.ClientServerContextResolver;
import net.fabricmc.api.ClientModInitializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Fabric client entrypoint for FriendShield.
 */
public final class FriendShieldClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger(FriendShieldConstants.MOD_NAME);

    @Override
    public void onInitializeClient() {
        FriendShieldApp.init();
        ClientServerContextResolver.registerEvents();
        FriendShieldApp.get().protection().registerFabricCallbacks();
        FriendShieldKeybinds.register();
        FriendShieldCommands.register();
        LOGGER.info("{} initialized cleanly for Minecraft 1.21.11", FriendShieldConstants.MOD_NAME);
    }
}

package dev.friendshield.client;

import dev.friendshield.FriendShieldConstants;
import dev.friendshield.client.command.FriendShieldCommands;
import dev.friendshield.client.input.FriendShieldKeybinds;
import dev.friendshield.client.server.ClientServerContextResolver;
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

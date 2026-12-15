package tasfiq.syxlorstudio.friendshield.client;

import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.client.command.FriendShieldCommands;
import tasfiq.syxlorstudio.friendshield.client.input.FriendShieldKeybinds;
import tasfiq.syxlorstudio.friendshield.client.server.ClientServerContextResolver;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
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
        String mcVersion = FabricLoader.getInstance()
                .getModContainer("minecraft")
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("unknown");
        LOGGER.info("{} initialized cleanly for Minecraft {}", FriendShieldConstants.MOD_NAME, mcVersion);
    }
}

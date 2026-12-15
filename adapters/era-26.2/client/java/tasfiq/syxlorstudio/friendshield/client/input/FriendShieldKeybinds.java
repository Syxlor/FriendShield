package tasfiq.syxlorstudio.friendshield.client.input;

import com.mojang.blaze3d.platform.InputConstants;
import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.client.FriendShieldApp;
import tasfiq.syxlorstudio.friendshield.client.gui.FriendShieldScreen;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.service.ServiceResult;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

import java.util.List;

/**
 * Registers FriendShield's keybind category and handles once-per-press keybind actions.
 */
public final class FriendShieldKeybinds {
    public static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(FriendShieldConstants.MOD_ID, "main")
    );

    private static KeyMapping openGuiKey;
    private static KeyMapping toggleProtectionKey;
    private static KeyMapping toggleMasterKey;
    private static volatile boolean pendingGuiOpen;

    private FriendShieldKeybinds() {
    }

    public static void register() {
        openGuiKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.friendshield.open_gui",
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_F8,
                CATEGORY
        ));
        toggleProtectionKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.friendshield.toggle_protection",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));
        toggleMasterKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.friendshield.toggle_master",
                InputConstants.Type.KEYSYM,
                InputConstants.UNKNOWN.getValue(),
                CATEGORY
        ));

        ClientTickEvents.END_CLIENT_TICK.register(FriendShieldKeybinds::onEndClientTick);
    }

    public static void requestOpenGuiNextTick() {
        pendingGuiOpen = true;
    }

    public static List<KeybindInfo> describeKeybinds() {
        return List.of(
                new KeybindInfo("Open FriendShield GUI", "key.friendshield.open_gui", boundLabel(openGuiKey)),
                new KeybindInfo("Toggle Attack Protection", "key.friendshield.toggle_protection", boundLabel(toggleProtectionKey)),
                new KeybindInfo("Toggle Master Switch", "key.friendshield.toggle_master", boundLabel(toggleMasterKey))
        );
    }

    private static String boundLabel(KeyMapping mapping) {
        if (mapping == null) {
            return "Unassigned";
        }
        return mapping.getTranslatedKeyMessage().getString();
    }

    private static void onEndClientTick(Minecraft client) {
        if (pendingGuiOpen) {
            pendingGuiOpen = false;
            client.gui.setScreen(new FriendShieldScreen(client.gui.screen()));
            return;
        }

        if (client.gui.screen() != null) {
            // Drain clicks when in menus/chat so queued presses do not fire unexpectedly on exit.
            while (openGuiKey != null && openGuiKey.consumeClick()) {
                // ignored while screen open
            }
            while (toggleProtectionKey != null && toggleProtectionKey.consumeClick()) {
                // ignored while screen open
            }
            while (toggleMasterKey != null && toggleMasterKey.consumeClick()) {
                // ignored while screen open
            }
            return;
        }

        while (openGuiKey != null && openGuiKey.consumeClick()) {
            client.gui.setScreen(new FriendShieldScreen(null));
        }

        while (toggleProtectionKey != null && toggleProtectionKey.consumeClick()) {
            ServiceResult<GlobalSettings> res = FriendShieldApp.get().settings().toggleAttackProtectionEnabled();
            if (client.player != null) {
                client.player.sendOverlayMessage(
                        Component.literal("[FriendShield] " + res.message()).withStyle(ChatFormatting.AQUA)
                );
            }
        }

        while (toggleMasterKey != null && toggleMasterKey.consumeClick()) {
            ServiceResult<GlobalSettings> res = FriendShieldApp.get().settings().toggleMasterEnabled();
            if (client.player != null) {
                client.player.sendOverlayMessage(
                        Component.literal("[FriendShield] " + res.message()).withStyle(ChatFormatting.GOLD)
                );
            }
        }
    }

    public record KeybindInfo(String actionName, String translationKey, String boundKey) {
    }
}

package tasfiq.syxlorstudio.friendshield.client.protection;

import tasfiq.syxlorstudio.friendshield.core.ProtectionDecision;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.service.SettingsService;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Throttled client-side feedback manager for blocked attacks and optional diagnostics (26.1-26.2).
 */
public final class ClientNotificationManager {
    private static final long THROTTLE_MS = 1500L;

    private final SettingsService settingsService;
    private final Map<String, Long> lastShownEpochMs = new ConcurrentHashMap<>();

    public ClientNotificationManager(SettingsService settingsService) {
        this.settingsService = settingsService;
    }

    public void notifyBlocked(ProtectionDecision decision, String actionLabel) {
        GlobalSettings settings = settingsService.snapshot();
        if (!settings.blockedAttackNotificationEnabled() || decision.matchedFriend() == null) {
            return;
        }
        String key = actionLabel + ":" + decision.matchedFriend().recordId();
        if (!shouldEmit(key)) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            Component msg = Component.literal("[FriendShield] Blocked " + actionLabel + " against "
                            + decision.matchedFriend().displayName())
                    .withStyle(ChatFormatting.AQUA);
            if (settings.blockedAttackActionbar()) {
                player.sendOverlayMessage(msg);
            } else {
                player.sendSystemMessage(msg);
            }
        }
    }

    public void notifyDiagnostic(ProtectionDecision decision) {
        GlobalSettings settings = settingsService.snapshot();
        if (!settings.diagnosticNotificationsEnabled() || decision.diagnosticMessage() == null) {
            return;
        }
        String key = "diag:" + decision.reason().name();
        if (!shouldEmit(key)) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            Component msg = Component.literal("[FriendShield] " + decision.diagnosticMessage())
                    .withStyle(ChatFormatting.YELLOW);
            player.sendOverlayMessage(msg);
        }
    }

    public void sendChatNotice(String text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null && text != null && !text.isBlank()) {
            player.sendSystemMessage(Component.literal("[FriendShield] " + text).withStyle(ChatFormatting.GOLD));
        }
    }

    public void clearThrottleState() {
        lastShownEpochMs.clear();
    }

    private boolean shouldEmit(String key) {
        long now = System.currentTimeMillis();
        Long prev = lastShownEpochMs.get(key);
        if (prev != null && (now - prev) < THROTTLE_MS) {
            return false;
        }
        lastShownEpochMs.put(key, now);
        return true;
    }
}

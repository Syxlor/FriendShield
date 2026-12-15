package tasfiq.syxlorstudio.friendshield.ui;

import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.UiMode;
import tasfiq.syxlorstudio.friendshield.service.FriendService;
import tasfiq.syxlorstudio.friendshield.service.ProfileService;
import tasfiq.syxlorstudio.friendshield.service.SettingsService;
import tasfiq.syxlorstudio.friendshield.storage.JsonFriendsRepository;
import tasfiq.syxlorstudio.friendshield.storage.JsonSettingsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class UiControllerAndThemeTest {

    @TempDir
    Path tempDir;

    @Test
    void persistsUiModeAndAccentColorAndComputesTheme() {
        Path backups = tempDir.resolve("backups");
        JsonSettingsRepository repo = new JsonSettingsRepository(tempDir.resolve("settings.json"), backups);
        SettingsService settingsService = new SettingsService(repo);
        settingsService.load();

        assertEquals(UiMode.CUSTOM, settingsService.snapshot().uiMode());
        assertEquals("#38BDF8", settingsService.snapshot().accentColor());

        assertTrue(settingsService.setUiMode(UiMode.VANILLA).success());
        assertTrue(settingsService.setAccentColor("#10b981").success());
        assertFalse(settingsService.setAccentColor("invalid").success());

        SettingsService reloaded = new SettingsService(repo);
        reloaded.load();
        assertEquals(UiMode.VANILLA, reloaded.snapshot().uiMode());
        assertEquals("#10B981", reloaded.snapshot().accentColor());

        UiTheme theme = new UiTheme(reloaded.snapshot().accentColor());
        assertEquals(0x10B981, theme.accentRgb());
        assertEquals(0xFF10B981, theme.accentArgb());
    }

    @Test
    void controllerClearsToastAcrossTabsAndSupportsInstantAddAndUndo() {
        Path backups = tempDir.resolve("backups");
        SettingsService settings = new SettingsService(new JsonSettingsRepository(tempDir.resolve("settings.json"), backups));
        FriendService friends = new FriendService(new JsonFriendsRepository(tempDir.resolve("friends.json"), backups), settings);
        ProfileService profiles = new ProfileService(friends, settings, tempDir.resolve("imports"), tempDir.resolve("exports"), "1.21.11");
        friends.updateServerContext(ServerContext.Mode.REMOTE, "play.test.net", "Test", true);

        FriendShieldController controller = new FriendShieldController(settings, friends, profiles);
        assertEquals(FriendShieldController.Tab.FRIENDS, controller.activeTab());

        controller.setQuickAddInput("AllyOne");
        controller.quickAdd(new ObservedPlayer(UUID.randomUUID(), "AllyOne", true));
        assertTrue(controller.isToastActive());
        assertEquals("", controller.quickAddInput());
        assertEquals(1, friends.listAll().size());

        FriendRecord added = friends.listAll().get(0);
        controller.removeFriendImmediate(added.recordId());
        assertEquals(0, friends.listAll().size());
        assertTrue(controller.toastShowUndo());

        // Switching tabs MUST clear any active toast so nothing bleeds across tabs
        controller.switchTab(FriendShieldController.Tab.PROTECTION);
        assertFalse(controller.isToastActive());
        assertFalse(controller.toastShowUndo());

        // Undo still restores cleanly from service stack
        controller.undoRemove();
        assertEquals(1, friends.listAll().size());
    }
}

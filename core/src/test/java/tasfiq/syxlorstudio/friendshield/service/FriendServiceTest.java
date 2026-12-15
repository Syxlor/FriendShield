package tasfiq.syxlorstudio.friendshield.service;

import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;
import tasfiq.syxlorstudio.friendshield.storage.JsonFriendsRepository;
import tasfiq.syxlorstudio.friendshield.storage.JsonSettingsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class FriendServiceTest {

    @TempDir
    Path tempDir;

    @Test
    void promotesUnresolvedFriendWhenEncounteredAndPreservesSettingsAndSupportsUndo() {
        Path backups = tempDir.resolve("backups");
        SettingsService settingsService = new SettingsService(new JsonSettingsRepository(tempDir.resolve("settings.json"), backups));
        FriendService friendService = new FriendService(new JsonFriendsRepository(tempDir.resolve("friends.json"), backups), settingsService);

        ServiceResult<FriendRecord> added = friendService.addFriend("HeroPlayer", null, FriendScopeType.GLOBAL, ServerContext.disconnected(), false);
        assertTrue(added.success());
        assertEquals(IdentityKind.UNRESOLVED, added.value().identity().kind());

        // Customize color and disable glow before player joins
        friendService.setNameTagColor(added.value().recordId(), "#F59E0B");
        friendService.setGlowEnabled(added.value().recordId(), false);

        // Player is observed on an authenticated server
        UUID realUuid = UUID.randomUUID();
        ServerContext server = ServerContext.remote("remote:play.server.net:25565", "Server", true, Set.of());
        friendService.onObservedPlayer(new ObservedPlayer(realUuid, "HeroPlayer", true), server);

        FriendRecord resolved = friendService.findByQuery("HeroPlayer").value();
        assertEquals(IdentityKind.AUTHENTICATED_UUID, resolved.identity().kind());
        assertEquals(realUuid, resolved.identity().uuid());
        assertEquals("#F59E0B", resolved.settings().nameTagColor());
        assertFalse(resolved.settings().glowEnabled());

        // Player changes username later -> old name kept in aliases
        friendService.onObservedPlayer(new ObservedPlayer(realUuid, "HeroRenamed", true), server);
        FriendRecord renamed = friendService.findByQuery("HeroRenamed").value();
        assertEquals(List.of("HeroPlayer"), renamed.identity().aliases());

        // Remove and undo
        assertTrue(friendService.removeFriend(renamed.recordId()).success());
        assertEquals(0, friendService.listAll().size());
        assertTrue(friendService.undoLastRemoval().success());
        assertEquals(1, friendService.listAll().size());
    }

    @Test
    void detectsConflictsAndPreventsOfflineIdentityPromotionToGlobal() {
        Path backups = tempDir.resolve("backups");
        SettingsService settingsService = new SettingsService(new JsonSettingsRepository(tempDir.resolve("settings.json"), backups));
        FriendService friendService = new FriendService(new JsonFriendsRepository(tempDir.resolve("friends.json"), backups), settingsService);

        ServerContext offlineServer = ServerContext.remote("remote:cracked.net:25565", "Cracked", false, Set.of());
        UUID offlineUuid = UUID.nameUUIDFromBytes("OfflinePlayer:Rogue".getBytes());
        ServiceResult<FriendRecord> added = friendService.addFriend(
                "Rogue", new ObservedPlayer(offlineUuid, "Rogue", false), FriendScopeType.GLOBAL, offlineServer, false
        );
        assertTrue(added.success());
        assertEquals(IdentityKind.OFFLINE_UUID, added.value().identity().kind());
        assertEquals(FriendScopeType.SERVER_ONLY, added.value().scope().type());

        // Cannot promote offline identity to GLOBAL
        assertFalse(friendService.setScopeGlobal(added.value().recordId()).success());

        // Duplicate add returns conflict
        ServiceResult<FriendRecord> duplicate = friendService.addFriend(
                "Rogue", new ObservedPlayer(offlineUuid, "Rogue", false), FriendScopeType.SERVER_ONLY, offlineServer, false
        );
        assertFalse(duplicate.success());
        assertTrue(duplicate.conflict());
    }

    @Test
    void supportsInstantQuickAddByIgnOrUuid() {
        Path backups = tempDir.resolve("backups");
        SettingsService settingsService = new SettingsService(new JsonSettingsRepository(tempDir.resolve("settings.json"), backups));
        FriendService friendService = new FriendService(new JsonFriendsRepository(tempDir.resolve("friends.json"), backups), settingsService);

        UUID targetUuid = UUID.randomUUID();
        ServiceResult<FriendRecord> byUuid = friendService.addFriendByIgnOrUuid(
                targetUuid.toString(), null, FriendScopeType.GLOBAL, ServerContext.disconnected()
        );
        assertTrue(byUuid.success());
        assertEquals(IdentityKind.AUTHENTICATED_UUID, byUuid.value().identity().kind());
        assertEquals(targetUuid, byUuid.value().identity().uuid());

        ServiceResult<FriendRecord> byIgn = friendService.addFriendByIgnOrUuid(
                "QuickPal", null, FriendScopeType.GLOBAL, ServerContext.disconnected()
        );
        assertTrue(byIgn.success());
        assertEquals(IdentityKind.UNRESOLVED, byIgn.value().identity().kind());

        assertFalse(friendService.addFriendByIgnOrUuid("   ", null, FriendScopeType.GLOBAL, ServerContext.disconnected()).success());
    }
}

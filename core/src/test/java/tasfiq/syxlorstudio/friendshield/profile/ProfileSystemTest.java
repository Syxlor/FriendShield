package tasfiq.syxlorstudio.friendshield.profile;

import tasfiq.syxlorstudio.friendshield.model.FriendIdentity;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScope;
import tasfiq.syxlorstudio.friendshield.model.FriendSettings;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.service.FriendService;
import tasfiq.syxlorstudio.friendshield.service.ProfileService;
import tasfiq.syxlorstudio.friendshield.service.ServiceResult;
import tasfiq.syxlorstudio.friendshield.service.SettingsService;
import tasfiq.syxlorstudio.friendshield.storage.JsonFriendsRepository;
import tasfiq.syxlorstudio.friendshield.storage.JsonSettingsRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ProfileSystemTest {

    @TempDir
    Path tempDir;

    @Test
    void exportsPreviewsMergesAndReplacesSafely() throws Exception {
        Path backups = tempDir.resolve("backups");
        Path importsDir = tempDir.resolve("imports");
        Path exportsDir = tempDir.resolve("exports");
        SettingsService settingsService = new SettingsService(new JsonSettingsRepository(tempDir.resolve("settings.json"), backups));
        FriendService friendService = new FriendService(new JsonFriendsRepository(tempDir.resolve("friends.json"), backups), settingsService);
        ProfileService profileService = new ProfileService(friendService, settingsService, importsDir, exportsDir);

        UUID sharedUuid = UUID.randomUUID();
        FriendRecord localAlly = FriendRecord.createNew(
                "Ally",
                FriendIdentity.authenticated(sharedUuid, "Ally", List.of()),
                FriendScope.global(),
                FriendSettings.defaults().withNameTagColor("#111111"),
                1000L
        );
        friendService.replaceAll(List.of(localAlly), false);

        // Export friend list with UUIDs stripped -> verify recipient gets unresolved entries
        ServiceResult<Path> exportedNoUuid = profileService.exportAll("Public Squad", "public_squad", false, false, false);
        assertTrue(exportedNoUuid.success());
        ProfileDocument decodedNoUuid = ProfileCodec.decode(Files.readString(exportedNoUuid.value(), StandardCharsets.UTF_8));
        assertFalse(decodedNoUuid.includesUuids());
        assertNull(decodedNoUuid.friends().get(0).identity().uuid());

        // Export with UUIDs, modify incoming settings, place into importsDir
        FriendRecord incomingConflict = new FriendRecord(
                1, UUID.randomUUID(), "Ally",
                FriendIdentity.authenticated(sharedUuid, "Ally", List.of()),
                FriendScope.global(),
                FriendSettings.defaults().withNameTagColor("#22C55E").withProtectionEnabled(false),
                1000L, 1000L
        );
        FriendRecord incomingNew = FriendRecord.createNew(
                "NewFriend",
                FriendIdentity.authenticated(UUID.randomUUID(), "NewFriend", List.of()),
                FriendScope.global(),
                FriendSettings.defaults(),
                1000L
        );
        ProfileDocument incomingDoc = new ProfileDocument(
                1, "friendshield", "1.21.11", 5000L, "Team Alpha",
                true, true, false, null,
                List.of(incomingConflict, incomingNew)
        );
        Files.createDirectories(importsDir);
        Path importFile = importsDir.resolve("team_alpha.fhprofile");
        String originalImportContent = ProfileCodec.encode(incomingDoc);
        Files.writeString(importFile, originalImportContent, StandardCharsets.UTF_8);

        ServiceResult<ProfileImportPreview> previewRes = profileService.previewImport("team_alpha");
        assertTrue(previewRes.success());
        assertEquals(1, previewRes.value().toAdd().size());
        assertEquals(1, previewRes.value().conflicts().size());

        // Merge keeping existing settings by default
        ServiceResult<ProfileImportPreview> mergeRes = profileService.importMerge("team_alpha", MergeConflictPolicy.KEEP_EXISTING, false);
        assertTrue(mergeRes.success());
        assertEquals(2, friendService.listAll().size());
        assertEquals("#111111", friendService.findByQuery("Ally").value().settings().nameTagColor());

        // Replace requires explicit confirmation
        assertFalse(profileService.importReplace("team_alpha", false, false).success());
        assertTrue(profileService.importReplace("team_alpha", true, false).success());
        assertEquals("#22C55E", friendService.findByQuery("Ally").value().settings().nameTagColor());

        // Recipient edits do not modify sender's imported file
        friendService.setNameTagColor(friendService.findByQuery("Ally").value().recordId(), "#FFFFFF");
        assertEquals(originalImportContent, Files.readString(importFile, StandardCharsets.UTF_8));
    }

    @Test
    void rejectsMalformedOversizedAndUnsafeProfilesWithoutChangingLocalState() throws Exception {
        Path backups = tempDir.resolve("backups");
        Path importsDir = tempDir.resolve("imports");
        Path exportsDir = tempDir.resolve("exports");
        SettingsService settingsService = new SettingsService(new JsonSettingsRepository(tempDir.resolve("settings.json"), backups));
        FriendService friendService = new FriendService(new JsonFriendsRepository(tempDir.resolve("friends.json"), backups), settingsService);
        ProfileService profileService = new ProfileService(friendService, settingsService, importsDir, exportsDir);

        Files.createDirectories(importsDir);
        Files.writeString(importsDir.resolve("bad_prop.fhprofile"), """
                {
                  "formatVersion": 1,
                  "modId": "friendshield",
                  "minMinecraftVersion": "1.21.11",
                  "exportedAtEpochMs": 1000,
                  "profileName": "Bad",
                  "unexpectedExecHook": "rm -rf /",
                  "friends": []
                }
                """, StandardCharsets.UTF_8);
        assertFalse(profileService.previewImport("bad_prop").success());

        Files.writeString(importsDir.resolve("future.fhprofile"), """
                {
                  "formatVersion": 99,
                  "modId": "friendshield",
                  "minMinecraftVersion": "1.21.11",
                  "exportedAtEpochMs": 1000,
                  "profileName": "Future",
                  "friends": []
                }
                """, StandardCharsets.UTF_8);
        assertFalse(profileService.previewImport("future").success());

        String huge = "x".repeat(ProfileCodec.MAX_PROFILE_BYTES + 10);
        Files.writeString(importsDir.resolve("huge.fhprofile"), huge, StandardCharsets.UTF_8);
        assertFalse(profileService.previewImport("huge").success());

        assertFalse(profileService.previewImport("../outside").success());

        // Clipboard import validation
        assertFalse(profileService.stageValidatedClipboardImport("{bad json").success());
        ServiceResult<String> staged = profileService.stageValidatedClipboardImport(
                ProfileCodec.encode(new ProfileDocument(
                        1, "friendshield", "1.21.11", 5000L, "Clip Squad",
                        false, false, false, null, List.of()
                ))
        );
        assertTrue(staged.success());
        assertTrue(Files.isRegularFile(importsDir.resolve(staged.value())));
    }
}

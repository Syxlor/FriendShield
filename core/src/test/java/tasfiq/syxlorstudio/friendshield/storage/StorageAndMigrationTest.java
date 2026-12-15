package tasfiq.syxlorstudio.friendshield.storage;

import tasfiq.syxlorstudio.friendshield.model.FriendIdentity;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScope;
import tasfiq.syxlorstudio.friendshield.model.FriendSettings;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class StorageAndMigrationTest {

    @TempDir
    Path tempDir;

    @Test
    void persistsAndRecoversFriendsFromBackupWhenPrimaryCorrupts() throws Exception {
        Path friendsPath = tempDir.resolve("friends.json");
        Path backupsDir = tempDir.resolve("backups");
        JsonFriendsRepository repo = new JsonFriendsRepository(friendsPath, backupsDir);

        FriendRecord alice = FriendRecord.createNew(
                "Alice",
                FriendIdentity.authenticated(UUID.randomUUID(), "Alice", List.of()),
                FriendScope.global(),
                FriendSettings.defaults().withNameTagColor("#22C55E"),
                1000L
        );
        repo.save(List.of(alice));
        // Second save creates a backup of the first save
        FriendRecord bob = FriendRecord.createNew(
                "Bob",
                FriendIdentity.unresolved("Bob", List.of()),
                FriendScope.global(),
                FriendSettings.defaults(),
                2000L
        );
        repo.save(List.of(alice, bob));

        // Corrupt primary file
        Files.writeString(friendsPath, "{corrupt json!!!", StandardCharsets.UTF_8);

        LoadResult<List<FriendRecord>> recovered = repo.load();
        assertTrue(recovered.recoveredFromBackup());
        assertEquals(1, recovered.value().size());
        assertEquals("Alice", recovered.value().get(0).displayName());
        assertTrue(Files.list(backupsDir).anyMatch(p -> p.getFileName().toString().contains(".corrupt-")));
    }

    @Test
    void migratesLegacyV0FriendsAndSettingsAndRejectsFutureSchema() throws Exception {
        Path backupsDir = tempDir.resolve("backups");
        Path settingsPath = tempDir.resolve("settings.json");
        Path friendsPath = tempDir.resolve("friends.json");

        Files.writeString(settingsPath, """
                {
                  "schemaVersion": 0,
                  "masterEnabled": false,
                  "protectionEnabled": true
                }
                """, StandardCharsets.UTF_8);
        Files.writeString(friendsPath, """
                {
                  "schemaVersion": 0,
                  "friends": [
                    {
                      "username": "LegacyPal",
                      "uuid": "123e4567-e89b-12d3-a456-426614174000",
                      "color": "#ff8800"
                    }
                  ]
                }
                """, StandardCharsets.UTF_8);

        JsonSettingsRepository settingsRepo = new JsonSettingsRepository(settingsPath, backupsDir);
        LoadResult<GlobalSettings> loadedSettings = settingsRepo.load();
        assertTrue(loadedSettings.migrated());
        assertFalse(loadedSettings.value().masterEnabled());
        assertTrue(loadedSettings.value().attackProtectionEnabled());

        JsonFriendsRepository friendsRepo = new JsonFriendsRepository(friendsPath, backupsDir);
        LoadResult<List<FriendRecord>> loadedFriends = friendsRepo.load();
        assertTrue(loadedFriends.migrated());
        assertEquals(1, loadedFriends.value().size());
        assertEquals("#FF8800", loadedFriends.value().get(0).settings().nameTagColor());

        // Future schema version cannot be silently guessed -> falls back to defaults & preserves corrupt file
        Files.writeString(settingsPath, """
                {
                  "schemaVersion": 999,
                  "masterEnabled": true
                }
                """, StandardCharsets.UTF_8);
        LoadResult<GlobalSettings> futureResult = settingsRepo.load();
        assertTrue(futureResult.recoveredFromBackup() || futureResult.resetToDefaults());
    }

    @Test
    void boundsRotatingBackupsToMaximumCount() throws Exception {
        Path friendsPath = tempDir.resolve("friends.json");
        Path backupsDir = tempDir.resolve("backups");
        JsonFriendsRepository repo = new JsonFriendsRepository(friendsPath, backupsDir);

        for (int i = 0; i < 15; i++) {
            repo.save(List.of(FriendRecord.createNew(
                    "User" + i,
                    FriendIdentity.unresolved("User" + i, List.of()),
                    FriendScope.global(),
                    FriendSettings.defaults(),
                    1000L + i
            )));
        }

        List<Path> backups = BackupManager.listBackups(backupsDir, "friends");
        assertTrue(backups.size() <= 10);
    }
}

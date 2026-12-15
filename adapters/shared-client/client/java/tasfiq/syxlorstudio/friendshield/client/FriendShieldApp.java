package tasfiq.syxlorstudio.friendshield.client;

import tasfiq.syxlorstudio.friendshield.client.protection.ClientNotificationManager;
import tasfiq.syxlorstudio.friendshield.client.protection.ClientProtectionAdapter;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.service.FriendService;
import tasfiq.syxlorstudio.friendshield.service.ProfileService;
import tasfiq.syxlorstudio.friendshield.service.SettingsService;
import tasfiq.syxlorstudio.friendshield.storage.JsonFriendsRepository;
import tasfiq.syxlorstudio.friendshield.storage.JsonSettingsRepository;
import tasfiq.syxlorstudio.friendshield.storage.LoadResult;
import tasfiq.syxlorstudio.friendshield.ui.FriendShieldController;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Singleton application container for client-side FriendShield services.
 */
public final class FriendShieldApp {
    public static final Logger LOGGER = LoggerFactory.getLogger("FriendShield");
    private static FriendShieldApp instance;

    private final Path rootDir;
    private final SettingsService settingsService;
    private final FriendService friendService;
    private final ProfileService profileService;
    private final FriendShieldController controller;
    private final ClientNotificationManager notificationManager;
    private final ClientProtectionAdapter protectionAdapter;

    private FriendShieldApp(Path rootDir) {
        this.rootDir = rootDir;
        Path backupsDir = rootDir.resolve("backups");
        Path settingsPath = rootDir.resolve("settings.json");
        Path friendsPath = rootDir.resolve("friends.json");
        Path importsDir = rootDir.resolve("imports");
        Path exportsDir = rootDir.resolve("exports");

        try {
            Files.createDirectories(rootDir);
            Files.createDirectories(backupsDir);
            Files.createDirectories(importsDir);
            Files.createDirectories(exportsDir);
        } catch (Exception ex) {
            LOGGER.warn("Could not pre-create FriendShield directories under {}: {}", rootDir, ex.getMessage());
        }

        this.settingsService = new SettingsService(new JsonSettingsRepository(settingsPath, backupsDir));
        LoadResult<GlobalSettings> settingsLoad = this.settingsService.load();
        if (settingsLoad.diagnosticMessage() != null) {
            LOGGER.info("Settings load: {}", settingsLoad.diagnosticMessage());
        }

        this.friendService = new FriendService(new JsonFriendsRepository(friendsPath, backupsDir), this.settingsService);
        LoadResult<List<FriendRecord>> friendsLoad = this.friendService.load();
        if (friendsLoad.diagnosticMessage() != null) {
            LOGGER.info("Friends load: {}", friendsLoad.diagnosticMessage());
        }

        String mcVersion = FabricLoader.getInstance()
                .getModContainer("minecraft")
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("1.21.11");

        this.profileService = new ProfileService(this.friendService, this.settingsService, importsDir, exportsDir, mcVersion);
        this.controller = new FriendShieldController(this.settingsService, this.friendService, this.profileService);
        this.notificationManager = new ClientNotificationManager(this.settingsService);
        this.protectionAdapter = new ClientProtectionAdapter(this.settingsService, this.friendService, this.notificationManager);
    }

    public static synchronized void init() {
        if (instance == null) {
            Path configDir = FabricLoader.getInstance().getConfigDir().resolve("friendshield");
            instance = new FriendShieldApp(configDir);
        }
    }

    public static FriendShieldApp get() {
        if (instance == null) {
            throw new IllegalStateException("FriendShieldApp accessed before client initialization");
        }
        return instance;
    }

    public Path rootDir() {
        return rootDir;
    }

    public SettingsService settings() {
        return settingsService;
    }

    public FriendService friends() {
        return friendService;
    }

    public ProfileService profiles() {
        return profileService;
    }

    public FriendShieldController controller() {
        return controller;
    }

    public ClientNotificationManager notifications() {
        return notificationManager;
    }

    public ClientProtectionAdapter protection() {
        return protectionAdapter;
    }
}

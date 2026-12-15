package tasfiq.syxlorstudio.friendshield.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.ServerBindingProfile;
import tasfiq.syxlorstudio.friendshield.model.UiMode;
import tasfiq.syxlorstudio.friendshield.ui.UiTheme;
import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Versioned JSON persistence for {@link GlobalSettings} with migrations, atomic writes, and backup recovery.
 */
public final class JsonSettingsRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger("FriendShield/Storage");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String BACKUP_PREFIX = "settings";
    private static final int MAX_BACKUPS = 10;

    private final Path settingsPath;
    private final Path backupsDir;

    public JsonSettingsRepository(Path settingsPath, Path backupsDir) {
        this.settingsPath = settingsPath;
        this.backupsDir = backupsDir;
    }

    public LoadResult<GlobalSettings> load() {
        if (!Files.exists(settingsPath)) {
            return LoadResult.ok(GlobalSettings.defaults(), false, null);
        }

        try {
            ParsedSettings parsed = readAndValidate(settingsPath);
            if (parsed.migrated) {
                BackupManager.createBackup(settingsPath, backupsDir, BACKUP_PREFIX, MAX_BACKUPS);
                saveWithoutBackup(parsed.settings);
            }
            return LoadResult.ok(parsed.settings, parsed.migrated,
                    parsed.migrated ? "Migrated settings.json to schema v" + FriendShieldConstants.SETTINGS_SCHEMA_VERSION : null);
        } catch (Exception primaryEx) {
            LOGGER.warn("Failed to load settings from {}: {}", settingsPath, primaryEx.getMessage());
            try {
                BackupManager.preserveCorruptFile(settingsPath, backupsDir, BACKUP_PREFIX);
            } catch (IOException backupErr) {
                LOGGER.warn("Failed to preserve corrupt settings file: {}", backupErr.getMessage());
            }

            try {
                for (Path backup : BackupManager.listBackups(backupsDir, BACKUP_PREFIX)) {
                    try {
                        ParsedSettings recovered = readAndValidate(backup);
                        saveWithoutBackup(recovered.settings);
                        return LoadResult.recovered(
                                recovered.settings,
                                "Recovered settings from backup " + backup.getFileName() + " after error: " + primaryEx.getMessage()
                        );
                    } catch (Exception ignored) {
                        // Try older backup
                    }
                }
            } catch (IOException listErr) {
                LOGGER.warn("Failed to inspect settings backups: {}", listErr.getMessage());
            }

            GlobalSettings defaults = GlobalSettings.defaults();
            return LoadResult.defaults(
                    defaults,
                    "Loaded default settings after corrupt settings.json (corrupt file preserved in backups): " + primaryEx.getMessage()
            );
        }
    }

    public void save(GlobalSettings settings) throws IOException {
        if (Files.exists(settingsPath)) {
            BackupManager.createBackup(settingsPath, backupsDir, BACKUP_PREFIX, MAX_BACKUPS);
        }
        saveWithoutBackup(settings);
    }

    private void saveWithoutBackup(GlobalSettings settings) throws IOException {
        JsonObject root = toJson(settings);
        AtomicFileStore.writeUtf8(settingsPath, GSON.toJson(root) + "\n");
    }

    public static JsonObject toJson(GlobalSettings settings) {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", FriendShieldConstants.SETTINGS_SCHEMA_VERSION);
        root.addProperty("masterEnabled", settings.masterEnabled());
        root.addProperty("attackProtectionEnabled", settings.attackProtectionEnabled());
        root.addProperty("projectileProtectionEnabled", settings.projectileProtectionEnabled());
        root.addProperty("projectileTrajectoryCheckEnabled", settings.projectileTrajectoryCheckEnabled());
        root.addProperty("blockedAttackNotificationEnabled", settings.blockedAttackNotificationEnabled());
        root.addProperty("blockedAttackActionbar", settings.blockedAttackActionbar());
        root.addProperty("diagnosticNotificationsEnabled", settings.diagnosticNotificationsEnabled());
        root.addProperty("uiMode", settings.uiMode().name());
        root.addProperty("accentColor", settings.accentColor());
        root.addProperty("lastSelectedTab", settings.lastSelectedTab());

        JsonArray profilesArray = new JsonArray();
        for (ServerBindingProfile profile : settings.networkProfiles()) {
            JsonObject profileObj = new JsonObject();
            profileObj.addProperty("id", profile.id());
            profileObj.addProperty("label", profile.label());
            JsonArray addrArray = new JsonArray();
            for (String addr : profile.addresses()) {
                addrArray.add(addr);
            }
            profileObj.add("addresses", addrArray);
            profilesArray.add(profileObj);
        }
        root.add("networkProfiles", profilesArray);
        return root;
    }

    public static GlobalSettings parseSettingsJson(String rawJson) {
        JsonElement element = JsonParser.parseString(rawJson);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("Settings root must be a JSON object");
        }
        return parseSettingsObject(element.getAsJsonObject()).settings;
    }

    private static ParsedSettings readAndValidate(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonElement element = JsonParser.parseString(raw);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("Settings root must be a JSON object");
        }
        return parseSettingsObject(element.getAsJsonObject());
    }

    private static ParsedSettings parseSettingsObject(JsonObject root) {
        int schemaVersion = readSchemaVersion(root);
        boolean migrated = false;
        if (schemaVersion < 0 || schemaVersion > FriendShieldConstants.SETTINGS_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported settings schemaVersion: " + schemaVersion);
        }
        if (schemaVersion == 0) {
            // Sequential deterministic migration v0 -> v1
            root = migrateV0ToV1(root);
            migrated = true;
        }

        boolean masterEnabled = readBoolean(root, "masterEnabled", true);
        boolean attackProtectionEnabled = readBoolean(root, "attackProtectionEnabled", true);
        boolean projectileProtectionEnabled = readBoolean(root, "projectileProtectionEnabled", true);
        boolean projectileTrajectoryCheckEnabled = readBoolean(root, "projectileTrajectoryCheckEnabled", true);
        boolean blockedNotification = readBoolean(root, "blockedAttackNotificationEnabled", true);
        boolean blockedActionbar = readBoolean(root, "blockedAttackActionbar", true);
        boolean diagnosticNotification = readBoolean(root, "diagnosticNotificationsEnabled", false);
        UiMode uiMode = UiMode.fromStringOrDefault(readString(root, "uiMode", UiMode.CUSTOM.name()), UiMode.CUSTOM);
        String rawAccent = readString(root, "accentColor", UiTheme.DEFAULT_ACCENT_HEX);
        String accentColor = FriendValidator.normalizeHexColor(rawAccent);
        String lastTab = readString(root, "lastSelectedTab", "FRIENDS");

        List<ServerBindingProfile> profiles = new ArrayList<>();
        if (root.has("networkProfiles") && !root.get("networkProfiles").isJsonNull()) {
            JsonArray arr = root.getAsJsonArray("networkProfiles");
            for (JsonElement elem : arr) {
                JsonObject obj = elem.getAsJsonObject();
                String id = requireNonBlankString(obj, "id", 64);
                String label = requireNonBlankString(obj, "label", 64);
                Set<String> addresses = new LinkedHashSet<>();
                if (obj.has("addresses") && obj.get("addresses").isJsonArray()) {
                    for (JsonElement addrElem : obj.getAsJsonArray("addresses")) {
                        addresses.add(FriendValidator.normalizeServerKey(addrElem.getAsString()));
                    }
                }
                profiles.add(new ServerBindingProfile(id, label, addresses));
            }
        }

        GlobalSettings settings = new GlobalSettings(
                FriendShieldConstants.SETTINGS_SCHEMA_VERSION,
                masterEnabled,
                attackProtectionEnabled,
                projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled,
                blockedNotification,
                blockedActionbar,
                diagnosticNotification,
                uiMode,
                accentColor,
                lastTab,
                profiles
        );
        return new ParsedSettings(settings, migrated);
    }

    private static JsonObject migrateV0ToV1(JsonObject legacy) {
        JsonObject v1 = legacy.deepCopy();
        v1.addProperty("schemaVersion", 1);
        if (!v1.has("attackProtectionEnabled") && v1.has("protectionEnabled")) {
            v1.addProperty("attackProtectionEnabled", v1.get("protectionEnabled").getAsBoolean());
        }
        return v1;
    }

    private static int readSchemaVersion(JsonObject root) {
        if (!root.has("schemaVersion")) {
            throw new IllegalArgumentException("Missing schemaVersion");
        }
        return root.get("schemaVersion").getAsInt();
    }

    private static boolean readBoolean(JsonObject root, String key, boolean fallback) {
        if (!root.has(key) || root.get(key).isJsonNull()) {
            return fallback;
        }
        JsonElement el = root.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Field '" + key + "' must be a boolean");
        }
        return el.getAsBoolean();
    }

    private static String readString(JsonObject root, String key, String fallback) {
        if (!root.has(key) || root.get(key).isJsonNull()) {
            return fallback;
        }
        JsonElement el = root.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Field '" + key + "' must be a string");
        }
        String value = el.getAsString().trim();
        return value.isEmpty() ? fallback : value;
    }

    private static String requireNonBlankString(JsonObject obj, String key, int maxLen) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive() || !obj.get(key).getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Missing string field '" + key + "'");
        }
        String val = obj.get(key).getAsString().trim();
        if (val.isEmpty() || val.length() > maxLen) {
            throw new IllegalArgumentException("Invalid length for field '" + key + "'");
        }
        return val;
    }

    private record ParsedSettings(GlobalSettings settings, boolean migrated) {
    }
}

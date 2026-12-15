package tasfiq.syxlorstudio.friendshield.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.model.FriendIdentity;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScope;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.FriendSettings;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;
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
import java.util.UUID;

/**
 * Versioned JSON persistence for {@link FriendRecord} lists with migrations, atomic writes, and backup recovery.
 */
public final class JsonFriendsRepository {
    private static final Logger LOGGER = LoggerFactory.getLogger("FriendShield/Storage");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final String BACKUP_PREFIX = "friends";
    private static final int MAX_BACKUPS = 10;

    private final Path friendsPath;
    private final Path backupsDir;

    public JsonFriendsRepository(Path friendsPath, Path backupsDir) {
        this.friendsPath = friendsPath;
        this.backupsDir = backupsDir;
    }

    public LoadResult<List<FriendRecord>> load() {
        if (!Files.exists(friendsPath)) {
            return LoadResult.ok(List.of(), false, null);
        }

        try {
            ParsedFriends parsed = readAndValidate(friendsPath);
            if (parsed.migrated) {
                BackupManager.createBackup(friendsPath, backupsDir, BACKUP_PREFIX, MAX_BACKUPS);
                saveWithoutBackup(parsed.friends);
            }
            return LoadResult.ok(
                    parsed.friends,
                    parsed.migrated,
                    parsed.migrated ? "Migrated friends.json to schema v" + FriendShieldConstants.FRIENDS_SCHEMA_VERSION : null
            );
        } catch (Exception primaryEx) {
            LOGGER.warn("Failed to load friends from {}: {}", friendsPath, primaryEx.getMessage());
            try {
                BackupManager.preserveCorruptFile(friendsPath, backupsDir, BACKUP_PREFIX);
            } catch (IOException backupErr) {
                LOGGER.warn("Failed to preserve corrupt friends file: {}", backupErr.getMessage());
            }

            try {
                for (Path backup : BackupManager.listBackups(backupsDir, BACKUP_PREFIX)) {
                    try {
                        ParsedFriends recovered = readAndValidate(backup);
                        saveWithoutBackup(recovered.friends);
                        return LoadResult.recovered(
                                recovered.friends,
                                "Recovered friend list from backup " + backup.getFileName() + " after error: " + primaryEx.getMessage()
                        );
                    } catch (Exception ignored) {
                        // Try older backup
                    }
                }
            } catch (IOException listErr) {
                LOGGER.warn("Failed to inspect friend backups: {}", listErr.getMessage());
            }

            return LoadResult.defaults(
                    List.of(),
                    "Started with an empty friend list after corrupt friends.json (corrupt file preserved in backups): " + primaryEx.getMessage()
            );
        }
    }

    public void save(List<FriendRecord> friends) throws IOException {
        if (Files.exists(friendsPath)) {
            BackupManager.createBackup(friendsPath, backupsDir, BACKUP_PREFIX, MAX_BACKUPS);
        }
        saveWithoutBackup(friends);
    }

    public Path createManualBackup() throws IOException {
        return BackupManager.createBackup(friendsPath, backupsDir, BACKUP_PREFIX, MAX_BACKUPS);
    }

    private void saveWithoutBackup(List<FriendRecord> friends) throws IOException {
        JsonObject root = new JsonObject();
        root.addProperty("schemaVersion", FriendShieldConstants.FRIENDS_SCHEMA_VERSION);
        JsonArray arr = new JsonArray();
        for (FriendRecord record : friends) {
            arr.add(recordToJson(record, true, true));
        }
        root.add("friends", arr);
        AtomicFileStore.writeUtf8(friendsPath, GSON.toJson(root) + "\n");
    }

    public static JsonObject recordToJson(FriendRecord record, boolean includeUuids, boolean includeServerBindings) {
        JsonObject obj = new JsonObject();
        obj.addProperty("schemaVersion", FriendShieldConstants.FRIENDS_SCHEMA_VERSION);
        obj.addProperty("recordId", record.recordId().toString());
        obj.addProperty("displayName", record.displayName());

        JsonObject idObj = new JsonObject();
        FriendIdentity id = record.identity();
        IdentityKind effectiveKind = (!includeUuids && (id.kind() == IdentityKind.AUTHENTICATED_UUID || id.kind() == IdentityKind.OFFLINE_UUID))
                ? IdentityKind.UNRESOLVED
                : id.kind();
        idObj.addProperty("kind", effectiveKind.name());
        if (includeUuids && id.uuid() != null) {
            idObj.addProperty("uuid", id.uuid().toString());
        }
        idObj.addProperty("primaryUsername", id.primaryUsername());
        JsonArray aliasesArr = new JsonArray();
        for (String alias : id.aliases()) {
            aliasesArr.add(alias);
        }
        idObj.add("aliases", aliasesArr);
        if (includeServerBindings && id.boundServerKey() != null) {
            idObj.addProperty("boundServerKey", id.boundServerKey());
        }
        obj.add("identity", idObj);

        JsonObject scopeObj = new JsonObject();
        FriendScope scope = record.scope();
        if (includeServerBindings) {
            scopeObj.addProperty("type", scope.type().name());
            JsonArray bindingsArr = new JsonArray();
            for (String binding : scope.serverBindings()) {
                bindingsArr.add(binding);
            }
            scopeObj.add("serverBindings", bindingsArr);
        } else {
            scopeObj.addProperty("type", FriendScopeType.GLOBAL.name());
            scopeObj.add("serverBindings", new JsonArray());
        }
        obj.add("scope", scopeObj);

        JsonObject settingsObj = new JsonObject();
        FriendSettings s = record.settings();
        settingsObj.addProperty("protectionEnabled", s.protectionEnabled());
        settingsObj.addProperty("glowEnabled", s.glowEnabled());
        settingsObj.addProperty("nameTagEnabled", s.nameTagEnabled());
        settingsObj.addProperty("nameTagColor", s.nameTagColor());
        obj.add("settings", settingsObj);

        obj.addProperty("createdAtEpochMs", record.createdAtEpochMs());
        obj.addProperty("updatedAtEpochMs", record.updatedAtEpochMs());
        return obj;
    }

    public static FriendRecord parseFriendRecord(JsonObject obj, long fallbackTimestamp) {
        UUID recordId = obj.has("recordId") && !obj.get("recordId").isJsonNull()
                ? FriendValidator.parseUuid(obj.get("recordId").getAsString())
                : UUID.randomUUID();
        String displayName = FriendValidator.validateDisplayName(requireString(obj, "displayName"));

        JsonObject idObj = requireObject(obj, "identity");
        IdentityKind kind = IdentityKind.valueOf(requireString(idObj, "kind"));
        String primaryUsername = FriendValidator.validateUsername(requireString(idObj, "primaryUsername"));
        UUID uuid = null;
        if (idObj.has("uuid") && !idObj.get("uuid").isJsonNull()) {
            uuid = FriendValidator.parseUuid(idObj.get("uuid").getAsString());
        }
        List<String> rawAliases = new ArrayList<>();
        if (idObj.has("aliases") && !idObj.get("aliases").isJsonNull()) {
            JsonArray arr = idObj.getAsJsonArray("aliases");
            for (JsonElement e : arr) {
                rawAliases.add(e.getAsString());
            }
        }
        List<String> aliases = FriendValidator.normalizeAliases(rawAliases, primaryUsername);
        String boundServerKey = null;
        if (idObj.has("boundServerKey") && !idObj.get("boundServerKey").isJsonNull()) {
            String rawKey = idObj.get("boundServerKey").getAsString();
            if (!rawKey.isBlank()) {
                boundServerKey = FriendValidator.normalizeServerKey(rawKey);
            }
        }
        FriendIdentity identity = new FriendIdentity(kind, uuid, primaryUsername, aliases, boundServerKey);

        JsonObject scopeObj = requireObject(obj, "scope");
        FriendScopeType scopeType = FriendScopeType.valueOf(requireString(scopeObj, "type"));
        Set<String> bindings = new LinkedHashSet<>();
        if (scopeObj.has("serverBindings") && !scopeObj.get("serverBindings").isJsonNull()) {
            for (JsonElement e : scopeObj.getAsJsonArray("serverBindings")) {
                bindings.add(FriendValidator.normalizeServerKey(e.getAsString()));
            }
        }
        FriendScope scope = new FriendScope(scopeType, bindings);

        JsonObject settingsObj = requireObject(obj, "settings");
        boolean protectionEnabled = readBoolean(settingsObj, "protectionEnabled", true);
        boolean glowEnabled = readBoolean(settingsObj, "glowEnabled", true);
        boolean nameTagEnabled = readBoolean(settingsObj, "nameTagEnabled", true);
        String color = settingsObj.has("nameTagColor") && !settingsObj.get("nameTagColor").isJsonNull()
                ? FriendValidator.normalizeHexColor(settingsObj.get("nameTagColor").getAsString())
                : FriendSettings.DEFAULT_COLOR;
        FriendSettings settings = new FriendSettings(protectionEnabled, glowEnabled, nameTagEnabled, color);

        long createdAt = obj.has("createdAtEpochMs") ? obj.get("createdAtEpochMs").getAsLong() : fallbackTimestamp;
        long updatedAt = obj.has("updatedAtEpochMs") ? obj.get("updatedAtEpochMs").getAsLong() : fallbackTimestamp;

        return new FriendRecord(
                FriendShieldConstants.FRIENDS_SCHEMA_VERSION,
                recordId,
                displayName,
                identity,
                scope,
                settings,
                createdAt,
                updatedAt
        );
    }

    private static ParsedFriends readAndValidate(Path path) throws IOException {
        String raw = Files.readString(path, StandardCharsets.UTF_8);
        JsonElement element = JsonParser.parseString(raw);
        if (!element.isJsonObject()) {
            throw new IllegalArgumentException("Friends root must be a JSON object");
        }
        JsonObject root = element.getAsJsonObject();
        if (!root.has("schemaVersion")) {
            throw new IllegalArgumentException("Missing schemaVersion in friends.json");
        }
        int schemaVersion = root.get("schemaVersion").getAsInt();
        boolean migrated = false;
        if (schemaVersion < 0 || schemaVersion > FriendShieldConstants.FRIENDS_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported friends schemaVersion: " + schemaVersion);
        }
        if (schemaVersion == 0) {
            root = migrateV0ToV1(root);
            migrated = true;
        }
        if (!root.has("friends") || !root.get("friends").isJsonArray()) {
            throw new IllegalArgumentException("Missing 'friends' array");
        }
        long now = System.currentTimeMillis();
        List<FriendRecord> records = new ArrayList<>();
        for (JsonElement el : root.getAsJsonArray("friends")) {
            if (!el.isJsonObject()) {
                throw new IllegalArgumentException("Friend entry must be a JSON object");
            }
            records.add(parseFriendRecord(el.getAsJsonObject(), now));
        }
        return new ParsedFriends(records, migrated);
    }

    private static JsonObject migrateV0ToV1(JsonObject legacy) {
        JsonObject v1 = new JsonObject();
        v1.addProperty("schemaVersion", 1);
        JsonArray out = new JsonArray();
        if (legacy.has("friends") && legacy.get("friends").isJsonArray()) {
            for (JsonElement elem : legacy.getAsJsonArray("friends")) {
                JsonObject old = elem.getAsJsonObject();
                JsonObject converted = new JsonObject();
                String username = old.has("username") ? old.get("username").getAsString() : old.get("displayName").getAsString();
                converted.addProperty("displayName", old.has("displayName") ? old.get("displayName").getAsString() : username);

                JsonObject idObj = new JsonObject();
                if (old.has("uuid") && !old.get("uuid").isJsonNull()) {
                    idObj.addProperty("kind", IdentityKind.AUTHENTICATED_UUID.name());
                    idObj.addProperty("uuid", old.get("uuid").getAsString());
                } else {
                    idObj.addProperty("kind", IdentityKind.UNRESOLVED.name());
                }
                idObj.addProperty("primaryUsername", username);
                idObj.add("aliases", new JsonArray());
                converted.add("identity", idObj);

                JsonObject scopeObj = new JsonObject();
                scopeObj.addProperty("type", FriendScopeType.GLOBAL.name());
                scopeObj.add("serverBindings", new JsonArray());
                converted.add("scope", scopeObj);

                JsonObject settingsObj = new JsonObject();
                settingsObj.addProperty("protectionEnabled", !old.has("protected") || old.get("protected").getAsBoolean());
                settingsObj.addProperty("glowEnabled", !old.has("glow") || old.get("glow").getAsBoolean());
                settingsObj.addProperty("nameTagEnabled", !old.has("nametag") || old.get("nametag").getAsBoolean());
                settingsObj.addProperty("nameTagColor", old.has("color") ? old.get("color").getAsString() : FriendSettings.DEFAULT_COLOR);
                converted.add("settings", settingsObj);
                out.add(converted);
            }
        }
        v1.add("friends", out);
        return v1;
    }

    private static JsonObject requireObject(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonObject()) {
            throw new IllegalArgumentException("Missing object field '" + key + "'");
        }
        return parent.getAsJsonObject(key);
    }

    private static String requireString(JsonObject parent, String key) {
        if (!parent.has(key) || !parent.get(key).isJsonPrimitive() || !parent.get(key).getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Missing string field '" + key + "'");
        }
        return parent.get(key).getAsString();
    }

    private static boolean readBoolean(JsonObject parent, String key, boolean fallback) {
        if (!parent.has(key) || parent.get(key).isJsonNull()) {
            return fallback;
        }
        JsonElement el = parent.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Field '" + key + "' must be a boolean");
        }
        return el.getAsBoolean();
    }

    private record ParsedFriends(List<FriendRecord> friends, boolean migrated) {
    }
}

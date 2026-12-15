package tasfiq.syxlorstudio.friendshield.profile;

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
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;
import tasfiq.syxlorstudio.friendshield.storage.JsonFriendsRepository;
import tasfiq.syxlorstudio.friendshield.storage.JsonSettingsRepository;
import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Strict, allowlist-validated JSON codec for .fhprofile files.
 * Rejects oversized inputs, unknown top-level/nested keys, invalid types, and unsafe values.
 */
public final class ProfileCodec {
    public static final int MAX_PROFILE_BYTES = 1024 * 1024;
    public static final int MAX_FRIENDS = 2000;

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();

    private static final Set<String> ALLOWED_ROOT_KEYS = Set.of(
            "formatVersion", "modId", "minMinecraftVersion", "exportedAtEpochMs", "profileName",
            "includesServerBindings", "includesUuids", "includesGlobalSettings", "globalSettings", "friends"
    );
    private static final Set<String> ALLOWED_FRIEND_KEYS = Set.of(
            "schemaVersion", "recordId", "displayName", "identity", "scope", "settings",
            "createdAtEpochMs", "updatedAtEpochMs"
    );
    private static final Set<String> ALLOWED_IDENTITY_KEYS = Set.of(
            "kind", "uuid", "primaryUsername", "aliases", "boundServerKey"
    );
    private static final Set<String> ALLOWED_SCOPE_KEYS = Set.of(
            "type", "serverBindings"
    );
    private static final Set<String> ALLOWED_SETTINGS_KEYS = Set.of(
            "protectionEnabled", "glowEnabled", "nameTagEnabled", "nameTagColor"
    );
    private static final Set<String> ALLOWED_GLOBAL_SETTINGS_KEYS = Set.of(
            "schemaVersion", "masterEnabled", "attackProtectionEnabled", "projectileProtectionEnabled",
            "projectileTrajectoryCheckEnabled", "blockedAttackNotificationEnabled", "blockedAttackActionbar",
            "diagnosticNotificationsEnabled", "uiMode", "accentColor", "lastSelectedTab", "networkProfiles"
    );

    private ProfileCodec() {
    }

    public static String encode(ProfileDocument doc) {
        JsonObject root = new JsonObject();
        root.addProperty("formatVersion", FriendShieldConstants.PROFILE_SCHEMA_VERSION);
        root.addProperty("modId", doc.modId());
        root.addProperty("minMinecraftVersion", doc.minMinecraftVersion());
        root.addProperty("exportedAtEpochMs", doc.exportedAtEpochMs());
        root.addProperty("profileName", doc.profileName());
        root.addProperty("includesServerBindings", doc.includesServerBindings());
        root.addProperty("includesUuids", doc.includesUuids());
        root.addProperty("includesGlobalSettings", doc.includesGlobalSettings());

        if (doc.includesGlobalSettings() && doc.globalSettings() != null) {
            root.add("globalSettings", JsonSettingsRepository.toJson(doc.globalSettings()));
        }

        JsonArray friendsArr = new JsonArray();
        for (FriendRecord record : doc.friends()) {
            friendsArr.add(JsonFriendsRepository.recordToJson(record, doc.includesUuids(), doc.includesServerBindings()));
        }
        root.add("friends", friendsArr);
        return GSON.toJson(root) + "\n";
    }

    public static ProfileDocument decode(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            throw new IllegalArgumentException("Profile file is empty");
        }
        byte[] bytes = rawJson.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > MAX_PROFILE_BYTES) {
            throw new IllegalArgumentException("Profile exceeds maximum allowed size of " + MAX_PROFILE_BYTES + " bytes");
        }

        JsonElement rootElement = JsonParser.parseString(rawJson);
        if (!rootElement.isJsonObject()) {
            throw new IllegalArgumentException("Profile root must be a JSON object");
        }
        JsonObject root = rootElement.getAsJsonObject();

        if (!root.has("formatVersion") || !root.get("formatVersion").isJsonPrimitive()
                || !root.get("formatVersion").getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Missing or invalid numeric formatVersion");
        }
        int formatVersion = root.get("formatVersion").getAsInt();
        if (formatVersion < 0 || formatVersion > FriendShieldConstants.PROFILE_SCHEMA_VERSION) {
            throw new IllegalArgumentException("Unsupported profile formatVersion: " + formatVersion);
        }
        if (formatVersion == 0) {
            root = migrateV0ToV1(root);
        }

        checkAllowedKeys(root, ALLOWED_ROOT_KEYS, "root");

        String modId = requireString(root, "modId", 32);
        if (!FriendShieldConstants.MOD_ID.equals(modId)) {
            throw new IllegalArgumentException("Profile modId mismatch: expected '" + FriendShieldConstants.MOD_ID + "', found '" + modId + "'");
        }
        String minMcVersion = requireString(root, "minMinecraftVersion", 32);
        long exportedAt = requireLong(root, "exportedAtEpochMs");
        String profileName = FriendValidator.validateDisplayName(requireString(root, "profileName", 64));

        boolean includesServerBindings = readBoolean(root, "includesServerBindings", false);
        boolean includesUuids = readBoolean(root, "includesUuids", false);
        boolean includesGlobalSettings = readBoolean(root, "includesGlobalSettings", false);

        GlobalSettings globalSettings = null;
        if (includesGlobalSettings && root.has("globalSettings") && !root.get("globalSettings").isJsonNull()) {
            if (!root.get("globalSettings").isJsonObject()) {
                throw new IllegalArgumentException("globalSettings must be a JSON object");
            }
            JsonObject gsObj = root.getAsJsonObject("globalSettings");
            checkAllowedKeys(gsObj, ALLOWED_GLOBAL_SETTINGS_KEYS, "globalSettings");
            globalSettings = JsonSettingsRepository.parseSettingsJson(gsObj.toString());
        }

        if (!root.has("friends") || !root.get("friends").isJsonArray()) {
            throw new IllegalArgumentException("Profile must contain a 'friends' array");
        }
        JsonArray friendsArr = root.getAsJsonArray("friends");
        if (friendsArr.size() > MAX_FRIENDS) {
            throw new IllegalArgumentException("Profile contains too many friends (" + friendsArr.size() + " > " + MAX_FRIENDS + ")");
        }

        long now = System.currentTimeMillis();
        List<FriendRecord> parsedFriends = new ArrayList<>(friendsArr.size());
        for (int i = 0; i < friendsArr.size(); i++) {
            JsonElement elem = friendsArr.get(i);
            if (!elem.isJsonObject()) {
                throw new IllegalArgumentException("Friend entry #" + i + " must be a JSON object");
            }
            JsonObject friendObj = elem.getAsJsonObject();
            validateFriendObjectKeys(friendObj, i);
            FriendRecord parsed = JsonFriendsRepository.parseFriendRecord(friendObj, now);
            // Imported records get fresh local recordIds so they never collide with local internal IDs unexpectedly.
            parsedFriends.add(new FriendRecord(
                    FriendShieldConstants.FRIENDS_SCHEMA_VERSION,
                    UUID.randomUUID(),
                    parsed.displayName(),
                    parsed.identity(),
                    parsed.scope(),
                    parsed.settings(),
                    now,
                    now
            ));
        }

        return new ProfileDocument(
                FriendShieldConstants.PROFILE_SCHEMA_VERSION,
                modId,
                minMcVersion,
                exportedAt,
                profileName,
                includesServerBindings,
                includesUuids,
                includesGlobalSettings,
                globalSettings,
                parsedFriends
        );
    }

    private static void validateFriendObjectKeys(JsonObject friendObj, int index) {
        checkAllowedKeys(friendObj, ALLOWED_FRIEND_KEYS, "friends[" + index + "]");
        if (friendObj.has("identity") && friendObj.get("identity").isJsonObject()) {
            JsonObject idObj = friendObj.getAsJsonObject("identity");
            checkAllowedKeys(idObj, ALLOWED_IDENTITY_KEYS, "friends[" + index + "].identity");
            if (idObj.has("aliases") && idObj.get("aliases").isJsonArray()
                    && idObj.getAsJsonArray("aliases").size() > 16) {
                throw new IllegalArgumentException("Too many aliases in friends[" + index + "]");
            }
        }
        if (friendObj.has("scope") && friendObj.get("scope").isJsonObject()) {
            JsonObject scopeObj = friendObj.getAsJsonObject("scope");
            checkAllowedKeys(scopeObj, ALLOWED_SCOPE_KEYS, "friends[" + index + "].scope");
            if (scopeObj.has("serverBindings") && scopeObj.get("serverBindings").isJsonArray()
                    && scopeObj.get("serverBindings").getAsJsonArray().size() > 64) {
                throw new IllegalArgumentException("Too many serverBindings in friends[" + index + "]");
            }
        }
        if (friendObj.has("settings") && friendObj.get("settings").isJsonObject()) {
            checkAllowedKeys(friendObj.getAsJsonObject("settings"), ALLOWED_SETTINGS_KEYS, "friends[" + index + "].settings");
        }
    }

    private static JsonObject migrateV0ToV1(JsonObject legacy) {
        JsonObject v1 = new JsonObject();
        v1.addProperty("formatVersion", 1);
        v1.addProperty("modId", legacy.has("modId") ? legacy.get("modId").getAsString() : FriendShieldConstants.MOD_ID);
        v1.addProperty("minMinecraftVersion", legacy.has("minMinecraftVersion") ? legacy.get("minMinecraftVersion").getAsString() : "1.21.11");
        v1.addProperty("exportedAtEpochMs", legacy.has("exportedAtEpochMs") ? legacy.get("exportedAtEpochMs").getAsLong() : System.currentTimeMillis());
        v1.addProperty("profileName", legacy.has("profileName") ? legacy.get("profileName").getAsString() : "Migrated Profile");
        v1.addProperty("includesServerBindings", false);
        v1.addProperty("includesUuids", true);
        v1.addProperty("includesGlobalSettings", false);

        JsonArray outFriends = new JsonArray();
        if (legacy.has("friends") && legacy.get("friends").isJsonArray()) {
            for (JsonElement elem : legacy.getAsJsonArray("friends")) {
                JsonObject old = elem.getAsJsonObject();
                String username = old.has("username") ? old.get("username").getAsString() : old.get("displayName").getAsString();
                UUID uuid = (old.has("uuid") && !old.get("uuid").isJsonNull())
                        ? FriendValidator.parseUuid(old.get("uuid").getAsString())
                        : null;
                FriendIdentity id = uuid != null
                        ? FriendIdentity.authenticated(uuid, FriendValidator.validateUsername(username), List.of())
                        : FriendIdentity.unresolved(FriendValidator.validateUsername(username), List.of());
                FriendSettings settings = new FriendSettings(
                        !old.has("protected") || old.get("protected").getAsBoolean(),
                        !old.has("glow") || old.get("glow").getAsBoolean(),
                        !old.has("nametag") || old.get("nametag").getAsBoolean(),
                        old.has("color") ? FriendValidator.normalizeHexColor(old.get("color").getAsString()) : FriendSettings.DEFAULT_COLOR
                );
                FriendRecord migratedRecord = new FriendRecord(
                        1,
                        UUID.randomUUID(),
                        old.has("displayName") ? FriendValidator.validateDisplayName(old.get("displayName").getAsString()) : username,
                        id,
                        new FriendScope(FriendScopeType.GLOBAL, Set.of()),
                        settings,
                        System.currentTimeMillis(),
                        System.currentTimeMillis()
                );
                outFriends.add(JsonFriendsRepository.recordToJson(migratedRecord, true, false));
            }
        }
        v1.add("friends", outFriends);
        return v1;
    }

    private static void checkAllowedKeys(JsonObject obj, Set<String> allowed, String path) {
        for (String key : obj.keySet()) {
            if (!allowed.contains(key)) {
                throw new IllegalArgumentException("Unexpected property '" + key + "' in " + path);
            }
        }
    }

    private static String requireString(JsonObject obj, String key, int maxLen) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive() || !obj.get(key).getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Missing string property '" + key + "'");
        }
        String value = obj.get(key).getAsString();
        if (value.isBlank() || value.length() > maxLen) {
            throw new IllegalArgumentException("Invalid length for property '" + key + "'");
        }
        return value;
    }

    private static long requireLong(JsonObject obj, String key) {
        if (!obj.has(key) || !obj.get(key).isJsonPrimitive() || !obj.get(key).getAsJsonPrimitive().isNumber()) {
            throw new IllegalArgumentException("Missing numeric property '" + key + "'");
        }
        return obj.get(key).getAsLong();
    }

    private static boolean readBoolean(JsonObject obj, String key, boolean fallback) {
        if (!obj.has(key) || obj.get(key).isJsonNull()) {
            return fallback;
        }
        JsonElement el = obj.get(key);
        if (!el.isJsonPrimitive() || !el.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException("Property '" + key + "' must be boolean");
        }
        return el.getAsBoolean();
    }
}

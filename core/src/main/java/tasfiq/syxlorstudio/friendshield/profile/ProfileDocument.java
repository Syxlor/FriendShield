package tasfiq.syxlorstudio.friendshield.profile;

import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;

import java.util.List;
import java.util.Objects;

/**
 * Portable, versioned .fhprofile document model.
 */
public final class ProfileDocument {
    private final int formatVersion;
    private final String modId;
    private final String minMinecraftVersion;
    private final long exportedAtEpochMs;
    private final String profileName;
    private final boolean includesServerBindings;
    private final boolean includesUuids;
    private final boolean includesGlobalSettings;
    private final GlobalSettings globalSettings;
    private final List<FriendRecord> friends;

    public ProfileDocument(
            int formatVersion,
            String modId,
            String minMinecraftVersion,
            long exportedAtEpochMs,
            String profileName,
            boolean includesServerBindings,
            boolean includesUuids,
            boolean includesGlobalSettings,
            GlobalSettings globalSettings,
            List<FriendRecord> friends
    ) {
        this.formatVersion = formatVersion;
        this.modId = Objects.requireNonNull(modId, "modId");
        this.minMinecraftVersion = Objects.requireNonNull(minMinecraftVersion, "minMinecraftVersion");
        this.exportedAtEpochMs = exportedAtEpochMs;
        this.profileName = Objects.requireNonNull(profileName, "profileName");
        this.includesServerBindings = includesServerBindings;
        this.includesUuids = includesUuids;
        this.includesGlobalSettings = includesGlobalSettings;
        this.globalSettings = globalSettings;
        this.friends = friends == null ? List.of() : List.copyOf(friends);
    }

    public int formatVersion() {
        return formatVersion;
    }

    public String modId() {
        return modId;
    }

    public String minMinecraftVersion() {
        return minMinecraftVersion;
    }

    public long exportedAtEpochMs() {
        return exportedAtEpochMs;
    }

    public String profileName() {
        return profileName;
    }

    public boolean includesServerBindings() {
        return includesServerBindings;
    }

    public boolean includesUuids() {
        return includesUuids;
    }

    public boolean includesGlobalSettings() {
        return includesGlobalSettings;
    }

    public GlobalSettings globalSettings() {
        return globalSettings;
    }

    public List<FriendRecord> friends() {
        return friends;
    }
}

package tasfiq.syxlorstudio.friendshield.core;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import java.util.UUID;

/**
 * Lightweight descriptor of an encountered player entity or tab-list entry.
 */
public final class ObservedPlayer {
    private final UUID uuid;
    private final String username;
    private final boolean authenticatedUuid;

    public ObservedPlayer(UUID uuid, String username, boolean authenticatedUuid) {
        this.uuid = uuid;
        this.username = username == null ? "" : username.trim();
        this.authenticatedUuid = authenticatedUuid;
    }

    /**
     * Infers whether a UUID matches Minecraft's deterministic offline-mode UUID v3 formula.
     */
    public static boolean isDeterministicOfflineUuid(UUID uuid, String username) {
        if (uuid == null || username == null || username.isBlank()) {
            return false;
        }
        if (uuid.version() != 3) {
            return false;
        }
        UUID expected = UUID.nameUUIDFromBytes(("OfflinePlayer:" + username.trim()).getBytes(StandardCharsets.UTF_8));
        return expected.equals(uuid);
    }

    public static ObservedPlayer fromMinecraftProfile(UUID uuid, String username, boolean serverOnlineModeLikely) {
        boolean isOffline = uuid != null && (uuid.version() == 3 || isDeterministicOfflineUuid(uuid, username));
        boolean auth = uuid != null && !isOffline && (uuid.version() == 4 || serverOnlineModeLikely);
        return new ObservedPlayer(uuid, username, auth);
    }

    public UUID uuid() {
        return uuid;
    }

    public String username() {
        return username;
    }

    public boolean authenticatedUuid() {
        return authenticatedUuid;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ObservedPlayer that)) return false;
        return authenticatedUuid == that.authenticatedUuid
                && Objects.equals(uuid, that.uuid)
                && username.equals(that.username);
    }

    @Override
    public int hashCode() {
        return Objects.hash(uuid, username, authenticatedUuid);
    }
}

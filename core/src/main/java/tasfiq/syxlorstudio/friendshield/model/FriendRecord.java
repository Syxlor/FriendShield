package tasfiq.syxlorstudio.friendshield.model;

import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;

import java.util.Objects;
import java.util.UUID;

/**
 * Complete friend domain record.
 */
public final class FriendRecord {
    private final int schemaVersion;
    private final UUID recordId;
    private final String displayName;
    private final FriendIdentity identity;
    private final FriendScope scope;
    private final FriendSettings settings;
    private final long createdAtEpochMs;
    private final long updatedAtEpochMs;

    public FriendRecord(
            int schemaVersion,
            UUID recordId,
            String displayName,
            FriendIdentity identity,
            FriendScope scope,
            FriendSettings settings,
            long createdAtEpochMs,
            long updatedAtEpochMs
    ) {
        this.schemaVersion = schemaVersion;
        this.recordId = Objects.requireNonNull(recordId, "recordId");
        this.displayName = Objects.requireNonNull(displayName, "displayName");
        this.identity = Objects.requireNonNull(identity, "identity");
        this.scope = Objects.requireNonNull(scope, "scope");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.createdAtEpochMs = createdAtEpochMs;
        this.updatedAtEpochMs = updatedAtEpochMs;
    }

    public static FriendRecord createNew(
            String displayName,
            FriendIdentity identity,
            FriendScope scope,
            FriendSettings settings,
            long nowEpochMs
    ) {
        return new FriendRecord(
                FriendShieldConstants.FRIENDS_SCHEMA_VERSION,
                UUID.randomUUID(),
                displayName,
                identity,
                scope,
                settings,
                nowEpochMs,
                nowEpochMs
        );
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public UUID recordId() {
        return recordId;
    }

    public String displayName() {
        return displayName;
    }

    public FriendIdentity identity() {
        return identity;
    }

    public FriendScope scope() {
        return scope;
    }

    public FriendSettings settings() {
        return settings;
    }

    public long createdAtEpochMs() {
        return createdAtEpochMs;
    }

    public long updatedAtEpochMs() {
        return updatedAtEpochMs;
    }

    public FriendRecord withSettings(FriendSettings newSettings, long nowEpochMs) {
        return new FriendRecord(schemaVersion, recordId, displayName, identity, scope, newSettings, createdAtEpochMs, nowEpochMs);
    }

    public FriendRecord withScope(FriendScope newScope, long nowEpochMs) {
        return new FriendRecord(schemaVersion, recordId, displayName, identity, newScope, settings, createdAtEpochMs, nowEpochMs);
    }

    public FriendRecord withIdentity(FriendIdentity newIdentity, long nowEpochMs) {
        return new FriendRecord(schemaVersion, recordId, displayName, newIdentity, scope, settings, createdAtEpochMs, nowEpochMs);
    }

    public FriendRecord withDisplayName(String newDisplayName, long nowEpochMs) {
        return new FriendRecord(schemaVersion, recordId, newDisplayName, identity, scope, settings, createdAtEpochMs, nowEpochMs);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FriendRecord that)) return false;
        return schemaVersion == that.schemaVersion
                && createdAtEpochMs == that.createdAtEpochMs
                && updatedAtEpochMs == that.updatedAtEpochMs
                && recordId.equals(that.recordId)
                && displayName.equals(that.displayName)
                && identity.equals(that.identity)
                && scope.equals(that.scope)
                && settings.equals(that.settings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(schemaVersion, recordId, displayName, identity, scope, settings, createdAtEpochMs, updatedAtEpochMs);
    }
}

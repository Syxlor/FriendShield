package tasfiq.syxlorstudio.friendshield.model;

import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Immutable identity metadata for a friend record.
 */
public final class FriendIdentity {
    private final IdentityKind kind;
    private final UUID uuid;
    private final String primaryUsername;
    private final List<String> aliases;
    private final String boundServerKey;

    public FriendIdentity(
            IdentityKind kind,
            UUID uuid,
            String primaryUsername,
            List<String> aliases,
            String boundServerKey
    ) {
        this.kind = Objects.requireNonNull(kind, "kind");
        this.uuid = uuid;
        this.primaryUsername = Objects.requireNonNull(primaryUsername, "primaryUsername");
        this.aliases = aliases == null ? List.of() : List.copyOf(aliases);
        this.boundServerKey = (boundServerKey == null || boundServerKey.isBlank()) ? null : boundServerKey;

        if ((kind == IdentityKind.AUTHENTICATED_UUID || kind == IdentityKind.OFFLINE_UUID) && uuid == null) {
            throw new IllegalArgumentException("UUID is required for identity kind " + kind);
        }
        if ((kind == IdentityKind.USERNAME_FALLBACK || kind == IdentityKind.UNRESOLVED) && uuid != null) {
            throw new IllegalArgumentException("UUID must be null for identity kind " + kind);
        }
    }

    public static FriendIdentity authenticated(UUID uuid, String username, List<String> aliases) {
        return new FriendIdentity(IdentityKind.AUTHENTICATED_UUID, uuid, username, aliases, null);
    }

    public static FriendIdentity offline(UUID uuid, String username, String boundServerKey, List<String> aliases) {
        return new FriendIdentity(IdentityKind.OFFLINE_UUID, uuid, username, aliases, boundServerKey);
    }

    public static FriendIdentity usernameFallback(String username, String boundServerKey, List<String> aliases) {
        return new FriendIdentity(IdentityKind.USERNAME_FALLBACK, null, username, aliases, boundServerKey);
    }

    public static FriendIdentity unresolved(String username, List<String> aliases) {
        return new FriendIdentity(IdentityKind.UNRESOLVED, null, username, aliases, null);
    }

    public IdentityKind kind() {
        return kind;
    }

    public UUID uuid() {
        return uuid;
    }

    public String primaryUsername() {
        return primaryUsername;
    }

    public String lowerPrimaryUsername() {
        return primaryUsername.toLowerCase(Locale.ROOT);
    }

    public List<String> aliases() {
        return aliases;
    }

    public String boundServerKey() {
        return boundServerKey;
    }

    public boolean isVerified() {
        return kind == IdentityKind.AUTHENTICATED_UUID;
    }

    public boolean isServerScopedIdentity() {
        return kind == IdentityKind.OFFLINE_UUID || kind == IdentityKind.USERNAME_FALLBACK;
    }

    public FriendIdentity withAliases(List<String> newAliases) {
        return new FriendIdentity(kind, uuid, primaryUsername, newAliases, boundServerKey);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FriendIdentity that)) return false;
        return kind == that.kind
                && Objects.equals(uuid, that.uuid)
                && primaryUsername.equals(that.primaryUsername)
                && aliases.equals(that.aliases)
                && Objects.equals(boundServerKey, that.boundServerKey);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, uuid, primaryUsername, aliases, boundServerKey);
    }
}

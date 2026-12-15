package tasfiq.syxlorstudio.friendshield.core;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Immutable snapshot of the current server or singleplayer connection context.
 */
public final class ServerContext {
    public enum Mode {
        NONE,
        SINGLEPLAYER,
        LAN,
        REMOTE
    }

    private static final ServerContext DISCONNECTED = new ServerContext(Mode.NONE, "", "", false, Set.of());

    private final Mode mode;
    private final String normalizedKey;
    private final String displayName;
    private final boolean onlineModeLikely;
    private final Set<String> effectiveBindingKeys;

    public ServerContext(
            Mode mode,
            String normalizedKey,
            String displayName,
            boolean onlineModeLikely,
            Set<String> aliasKeys
    ) {
        this.mode = Objects.requireNonNull(mode, "mode");
        this.normalizedKey = normalizedKey == null ? "" : normalizedKey;
        this.displayName = displayName == null ? "" : displayName;
        this.onlineModeLikely = onlineModeLikely;
        if (mode == Mode.NONE || this.normalizedKey.isEmpty()) {
            this.effectiveBindingKeys = Set.of();
        } else {
            Set<String> keys = new LinkedHashSet<>();
            keys.add(this.normalizedKey);
            if (aliasKeys != null) {
                for (String alias : aliasKeys) {
                    if (alias != null && !alias.isBlank()) {
                        keys.add(alias);
                    }
                }
            }
            this.effectiveBindingKeys = Collections.unmodifiableSet(keys);
        }
    }

    public static ServerContext disconnected() {
        return DISCONNECTED;
    }

    public static ServerContext singleplayer(String worldKey, String displayName, Set<String> aliasKeys) {
        return new ServerContext(Mode.SINGLEPLAYER, worldKey, displayName, true, aliasKeys);
    }

    public static ServerContext lan(String lanKey, String displayName, boolean onlineModeLikely, Set<String> aliasKeys) {
        return new ServerContext(Mode.LAN, lanKey, displayName, onlineModeLikely, aliasKeys);
    }

    public static ServerContext remote(String remoteKey, String displayName, boolean onlineModeLikely, Set<String> aliasKeys) {
        return new ServerContext(Mode.REMOTE, remoteKey, displayName, onlineModeLikely, aliasKeys);
    }

    public Mode mode() {
        return mode;
    }

    public String normalizedKey() {
        return normalizedKey;
    }

    public String displayName() {
        return displayName;
    }

    public boolean onlineModeLikely() {
        return onlineModeLikely;
    }

    public Set<String> effectiveBindingKeys() {
        return effectiveBindingKeys;
    }

    public boolean isConnected() {
        return mode != Mode.NONE && !normalizedKey.isEmpty();
    }

    public boolean matches(String bindingKey) {
        return bindingKey != null && !bindingKey.isEmpty() && effectiveBindingKeys.contains(bindingKey);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ServerContext that)) return false;
        return onlineModeLikely == that.onlineModeLikely
                && mode == that.mode
                && normalizedKey.equals(that.normalizedKey)
                && displayName.equals(that.displayName)
                && effectiveBindingKeys.equals(that.effectiveBindingKeys);
    }

    @Override
    public int hashCode() {
        return Objects.hash(mode, normalizedKey, displayName, onlineModeLikely, effectiveBindingKeys);
    }
}

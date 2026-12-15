package tasfiq.syxlorstudio.friendshield.model;

import java.util.Objects;
import java.util.Set;

/**
 * Immutable server scope configuration for a friend record.
 */
public final class FriendScope {
    private final FriendScopeType type;
    private final Set<String> serverBindings;

    public FriendScope(FriendScopeType type, Set<String> serverBindings) {
        this.type = Objects.requireNonNull(type, "type");
        this.serverBindings = serverBindings == null ? Set.of() : Set.copyOf(serverBindings);
    }

    public static FriendScope global() {
        return new FriendScope(FriendScopeType.GLOBAL, Set.of());
    }

    public static FriendScope serverOnly(Set<String> bindings) {
        return new FriendScope(FriendScopeType.SERVER_ONLY, bindings);
    }

    public FriendScopeType type() {
        return type;
    }

    public Set<String> serverBindings() {
        return serverBindings;
    }

    public boolean matches(Set<String> effectiveServerKeys) {
        if (type == FriendScopeType.GLOBAL) {
            return true;
        }
        if (effectiveServerKeys == null || effectiveServerKeys.isEmpty() || serverBindings.isEmpty()) {
            return false;
        }
        for (String binding : serverBindings) {
            if (effectiveServerKeys.contains(binding)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FriendScope that)) return false;
        return type == that.type && serverBindings.equals(that.serverBindings);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, serverBindings);
    }
}

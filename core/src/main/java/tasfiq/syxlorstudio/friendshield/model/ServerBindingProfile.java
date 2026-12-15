package tasfiq.syxlorstudio.friendshield.model;

import java.util.Objects;
import java.util.Set;

/**
 * User-managed group of equivalent server connection keys (for example, multiple proxy hostnames).
 */
public final class ServerBindingProfile {
    private final String id;
    private final String label;
    private final Set<String> addresses;

    public ServerBindingProfile(String id, String label, Set<String> addresses) {
        this.id = Objects.requireNonNull(id, "id");
        this.label = Objects.requireNonNull(label, "label");
        this.addresses = addresses == null ? Set.of() : Set.copyOf(addresses);
    }

    public String id() {
        return id;
    }

    public String label() {
        return label;
    }

    public Set<String> addresses() {
        return addresses;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ServerBindingProfile that)) return false;
        return id.equals(that.id) && label.equals(that.label) && addresses.equals(that.addresses);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, label, addresses);
    }
}

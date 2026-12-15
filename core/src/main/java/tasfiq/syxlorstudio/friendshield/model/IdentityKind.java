package tasfiq.syxlorstudio.friendshield.model;

/**
 * Confidence level and source of a friend's identity.
 */
public enum IdentityKind {
    /**
     * Globally verified Mojang/authenticated UUID (typically UUID v4).
     */
    AUTHENTICATED_UUID,
    /**
     * Offline-mode deterministic UUID (typically UUID v3), bound to a server context.
     */
    OFFLINE_UUID,
    /**
     * Explicit username fallback constrained to specific server bindings.
     */
    USERNAME_FALLBACK,
    /**
     * Username added while the target player was not present; cannot block attacks until resolved.
     */
    UNRESOLVED
}

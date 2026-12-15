package tasfiq.syxlorstudio.friendshield.model;

/**
 * Controls whether FriendShield renders its Custom layered interface or native Minecraft Vanilla UI controls.
 */
public enum UiMode {
    CUSTOM,
    VANILLA;

    public static UiMode fromStringOrDefault(String raw, UiMode fallback) {
        if (raw == null || raw.isBlank()) {
            return fallback;
        }
        String normalized = raw.trim().toUpperCase();
        for (UiMode mode : values()) {
            if (mode.name().equals(normalized)) {
                return mode;
            }
        }
        return fallback;
    }
}

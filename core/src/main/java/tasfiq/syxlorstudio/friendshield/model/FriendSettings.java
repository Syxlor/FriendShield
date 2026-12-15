package tasfiq.syxlorstudio.friendshield.model;

import java.util.Objects;

/**
 * Per-friend protection and visual customization settings.
 */
public final class FriendSettings {
    public static final String DEFAULT_COLOR = "#38BDF8";

    private final boolean protectionEnabled;
    private final boolean glowEnabled;
    private final boolean nameTagEnabled;
    private final String nameTagColor;

    public FriendSettings(
            boolean protectionEnabled,
            boolean glowEnabled,
            boolean nameTagEnabled,
            String nameTagColor
    ) {
        this.protectionEnabled = protectionEnabled;
        this.glowEnabled = glowEnabled;
        this.nameTagEnabled = nameTagEnabled;
        this.nameTagColor = Objects.requireNonNull(nameTagColor, "nameTagColor");
    }

    public static FriendSettings defaults() {
        return new FriendSettings(true, true, true, DEFAULT_COLOR);
    }

    public boolean protectionEnabled() {
        return protectionEnabled;
    }

    public boolean glowEnabled() {
        return glowEnabled;
    }

    public boolean nameTagEnabled() {
        return nameTagEnabled;
    }

    public String nameTagColor() {
        return nameTagColor;
    }

    public int rgb() {
        return Integer.parseInt(nameTagColor.substring(1), 16) & 0x00FFFFFF;
    }

    public int argb() {
        return 0xFF000000 | rgb();
    }

    public FriendSettings withProtectionEnabled(boolean value) {
        return new FriendSettings(value, glowEnabled, nameTagEnabled, nameTagColor);
    }

    public FriendSettings withGlowEnabled(boolean value) {
        return new FriendSettings(protectionEnabled, value, nameTagEnabled, nameTagColor);
    }

    public FriendSettings withNameTagEnabled(boolean value) {
        return new FriendSettings(protectionEnabled, glowEnabled, value, nameTagColor);
    }

    public FriendSettings withNameTagColor(String value) {
        return new FriendSettings(protectionEnabled, glowEnabled, nameTagEnabled, value);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof FriendSettings that)) return false;
        return protectionEnabled == that.protectionEnabled
                && glowEnabled == that.glowEnabled
                && nameTagEnabled == that.nameTagEnabled
                && nameTagColor.equals(that.nameTagColor);
    }

    @Override
    public int hashCode() {
        return Objects.hash(protectionEnabled, glowEnabled, nameTagEnabled, nameTagColor);
    }
}

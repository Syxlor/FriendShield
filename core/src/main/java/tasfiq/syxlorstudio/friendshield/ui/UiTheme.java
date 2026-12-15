package tasfiq.syxlorstudio.friendshield.ui;

import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;

import java.util.List;

/**
 * Dynamic accent color presets and derived ARGB color calculations for Custom UI mode.
 */
public final class UiTheme {
    public static final String DEFAULT_ACCENT_HEX = "#38BDF8";

    public record AccentPreset(String name, String hex) {
    }

    public static final List<AccentPreset> ACCENT_PRESETS = List.of(
            new AccentPreset("Blue", "#38BDF8"),
            new AccentPreset("Indigo", "#6366F1"),
            new AccentPreset("Emerald", "#10B981"),
            new AccentPreset("Amber", "#F59E0B"),
            new AccentPreset("Rose", "#F43F5E"),
            new AccentPreset("Violet", "#A855F7")
    );

    public static final int BG_SCRIM = 0x88040810;
    public static final int BG_MODAL = 0xF20B121E;
    public static final int BG_HEADER = 0xFF0F1929;
    public static final int BG_CARD = 0xFF121B2B;
    public static final int BG_CARD_ALT = 0xFF162236;
    public static final int BG_CALLOUT = 0xFF0E1726;

    public static final int BORDER_SUBTLE = 0xFF1E2D45;
    public static final int TEXT_PRIMARY = 0xFFF8FAFC;
    public static final int TEXT_SECONDARY = 0xFF94A3B8;
    public static final int TEXT_MUTED = 0xFF64748B;

    public static final int SUCCESS_ON = 0xFF10B981;
    public static final int DANGER_BG = 0xFF7F1D1D;
    public static final int DANGER_HOVER = 0xFFB91C1C;
    public static final int DANGER_BORDER = 0xFFEF4444;

    private final String accentHex;
    private final int accentRgb;
    private final int accentArgb;
    private final int primaryButtonBg;
    private final int primaryButtonHoverBg;
    private final int badgeBg;

    public UiTheme(String rawHex) {
        String normalized = DEFAULT_ACCENT_HEX;
        if (rawHex != null && FriendValidator.isValidHexColor(rawHex)) {
            normalized = FriendValidator.normalizeHexColor(rawHex);
        }
        this.accentHex = normalized;
        this.accentRgb = Integer.parseInt(normalized.substring(1), 16) & 0x00FFFFFF;
        this.accentArgb = 0xFF000000 | this.accentRgb;
        this.primaryButtonBg = darkenRgb(this.accentRgb, 0.58f);
        this.primaryButtonHoverBg = darkenRgb(this.accentRgb, 0.80f);
        this.badgeBg = blendRgb(0x0B121E, this.accentRgb, 0.18f);
    }

    public String accentHex() {
        return accentHex;
    }

    public int accentRgb() {
        return accentRgb;
    }

    public int accentArgb() {
        return accentArgb;
    }

    public int primaryButtonBg() {
        return primaryButtonBg;
    }

    public int primaryButtonHoverBg() {
        return primaryButtonHoverBg;
    }

    public int badgeBg() {
        return badgeBg;
    }

    private static int darkenRgb(int rgb, float factor) {
        int r = Math.max(0, Math.min(255, Math.round(((rgb >> 16) & 0xFF) * factor)));
        int g = Math.max(0, Math.min(255, Math.round(((rgb >> 8) & 0xFF) * factor)));
        int b = Math.max(0, Math.min(255, Math.round((rgb & 0xFF) * factor)));
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }

    private static int blendRgb(int baseRgb, int overlayRgb, float t) {
        int r = Math.round(((baseRgb >> 16) & 0xFF) * (1 - t) + ((overlayRgb >> 16) & 0xFF) * t);
        int g = Math.round(((baseRgb >> 8) & 0xFF) * (1 - t) + ((overlayRgb >> 8) & 0xFF) * t);
        int b = Math.round((baseRgb & 0xFF) * (1 - t) + (overlayRgb & 0xFF) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | b;
    }
}

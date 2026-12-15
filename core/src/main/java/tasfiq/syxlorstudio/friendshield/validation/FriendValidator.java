package tasfiq.syxlorstudio.friendshield.validation;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Pure validation and normalization helpers for usernames, UUIDs, colors, server keys, and safe filenames.
 */
public final class FriendValidator {
    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Pattern HEX_COLOR_PATTERN = Pattern.compile("^#?[0-9A-Fa-f]{6}$");
    private static final Pattern UNDASHED_UUID_PATTERN = Pattern.compile("^[0-9A-Fa-f]{32}$");
    private static final Pattern SAFE_FILENAME_PATTERN = Pattern.compile("^[A-Za-z0-9._-]{1,80}$");
    private static final int DEFAULT_MC_PORT = 25565;

    private FriendValidator() {
    }

    public static String validateUsername(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Username cannot be null");
        }
        String trimmed = raw.trim();
        if (!USERNAME_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Username must be 1-16 alphanumeric or underscore characters");
        }
        return trimmed;
    }

    public static boolean isValidUsername(String raw) {
        return raw != null && USERNAME_PATTERN.matcher(raw.trim()).matches();
    }

    public static String validateDisplayName(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Display name cannot be null");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || trimmed.length() > 32 || containsControlChars(trimmed)) {
            throw new IllegalArgumentException("Display name must be 1-32 printable characters");
        }
        return trimmed;
    }

    public static UUID parseUuid(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("UUID cannot be null");
        }
        String trimmed = raw.trim();
        if (UNDASHED_UUID_PATTERN.matcher(trimmed).matches()) {
            String dashed = trimmed.substring(0, 8) + "-"
                    + trimmed.substring(8, 12) + "-"
                    + trimmed.substring(12, 16) + "-"
                    + trimmed.substring(16, 20) + "-"
                    + trimmed.substring(20, 32);
            return UUID.fromString(dashed);
        }
        try {
            return UUID.fromString(trimmed);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("Invalid UUID: " + trimmed, ex);
        }
    }

    public static String normalizeHexColor(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Color cannot be null");
        }
        String trimmed = raw.trim();
        if (!HEX_COLOR_PATTERN.matcher(trimmed).matches()) {
            throw new IllegalArgumentException("Color must be a 6-digit hex code such as #38BDF8");
        }
        String hex = trimmed.startsWith("#") ? trimmed.substring(1) : trimmed;
        return "#" + hex.toUpperCase(Locale.ROOT);
    }

    public static boolean isValidHexColor(String raw) {
        return raw != null && HEX_COLOR_PATTERN.matcher(raw.trim()).matches();
    }

    public static List<String> normalizeAliases(List<String> rawAliases, String primaryUsername) {
        if (rawAliases == null || rawAliases.isEmpty()) {
            return List.of();
        }
        Set<String> seenLower = new LinkedHashSet<>();
        if (primaryUsername != null) {
            seenLower.add(primaryUsername.toLowerCase(Locale.ROOT));
        }
        List<String> result = new ArrayList<>();
        for (String alias : rawAliases) {
            if (alias == null) {
                continue;
            }
            String normalized = alias.trim();
            if (!isValidUsername(normalized)) {
                throw new IllegalArgumentException("Invalid alias username: " + alias);
            }
            if (seenLower.add(normalized.toLowerCase(Locale.ROOT))) {
                result.add(normalized);
                if (result.size() >= 16) {
                    break;
                }
            }
        }
        return List.copyOf(result);
    }

    public static String normalizeServerKey(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("Server key cannot be null");
        }
        String trimmed = raw.trim();
        if (trimmed.isEmpty() || containsControlChars(trimmed) || trimmed.length() > 255) {
            throw new IllegalArgumentException("Invalid server key");
        }
        String lower = trimmed.toLowerCase(Locale.ROOT);
        if (lower.startsWith("singleplayer:")) {
            String world = trimmed.substring("singleplayer:".length()).trim();
            if (world.isEmpty() || world.contains("/") || world.contains("\\") || world.contains("..")) {
                throw new IllegalArgumentException("Invalid singleplayer server key");
            }
            return "singleplayer:" + world.toLowerCase(Locale.ROOT);
        }
        if (lower.startsWith("lan:")) {
            String portPart = trimmed.substring("lan:".length()).trim();
            int port = parsePort(portPart);
            return "lan:" + port;
        }
        String hostPort = lower.startsWith("remote:") ? trimmed.substring("remote:".length()).trim() : trimmed;
        return normalizeRemoteHostPort(hostPort);
    }

    public static String normalizeRemoteHostPort(String rawAddress) {
        if (rawAddress == null) {
            throw new IllegalArgumentException("Address cannot be null");
        }
        String trimmed = rawAddress.trim().toLowerCase(Locale.ROOT);
        if (trimmed.isEmpty() || containsControlChars(trimmed) || trimmed.contains(" ") || trimmed.contains("/") || trimmed.contains("\\")) {
            throw new IllegalArgumentException("Invalid server address: " + rawAddress);
        }

        String host;
        int port = DEFAULT_MC_PORT;

        if (trimmed.startsWith("[")) {
            int closeBracket = trimmed.indexOf(']');
            if (closeBracket <= 1) {
                throw new IllegalArgumentException("Invalid bracketed IPv6 address: " + rawAddress);
            }
            host = trimmed.substring(1, closeBracket);
            String remainder = trimmed.substring(closeBracket + 1);
            if (!remainder.isEmpty()) {
                if (!remainder.startsWith(":")) {
                    throw new IllegalArgumentException("Invalid port suffix in address: " + rawAddress);
                }
                port = parsePort(remainder.substring(1));
            }
            return "remote:[" + host + "]:" + port;
        }

        long colonCount = trimmed.chars().filter(ch -> ch == ':').count();
        if (colonCount > 1) {
            // Bare IPv6 address without port
            return "remote:[" + trimmed + "]:" + DEFAULT_MC_PORT;
        } else if (colonCount == 1) {
            int idx = trimmed.indexOf(':');
            host = trimmed.substring(0, idx);
            port = parsePort(trimmed.substring(idx + 1));
        } else {
            host = trimmed;
        }

        while (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isEmpty() || host.contains("..")) {
            throw new IllegalArgumentException("Invalid server host: " + rawAddress);
        }
        return "remote:" + host + ":" + port;
    }

    public static String normalizeProfileFileName(String rawName) {
        if (rawName == null) {
            throw new IllegalArgumentException("Profile file name cannot be null");
        }
        String trimmed = rawName.trim();
        if (trimmed.isEmpty() || trimmed.contains("/") || trimmed.contains("\\") || trimmed.contains("..") || trimmed.contains(":")) {
            throw new IllegalArgumentException("Unsafe profile file name: " + rawName);
        }
        String withExt = trimmed.toLowerCase(Locale.ROOT).endsWith(".fhprofile") ? trimmed : trimmed + ".fhprofile";
        if (!SAFE_FILENAME_PATTERN.matcher(withExt).matches()) {
            throw new IllegalArgumentException("Profile file name contains unsupported characters: " + rawName);
        }
        return withExt;
    }

    private static int parsePort(String portText) {
        try {
            int port = Integer.parseInt(portText);
            if (port < 1 || port > 65535) {
                throw new IllegalArgumentException("Port out of range: " + portText);
            }
            return port;
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Invalid port: " + portText, ex);
        }
    }

    private static boolean containsControlChars(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (Character.isISOControl(text.charAt(i))) {
                return true;
            }
        }
        return false;
    }
}

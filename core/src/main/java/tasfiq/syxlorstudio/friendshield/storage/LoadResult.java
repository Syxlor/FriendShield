package tasfiq.syxlorstudio.friendshield.storage;

/**
 * Outcome of loading persisted state, including recovery and migration diagnostics.
 */
public record LoadResult<T>(
        T value,
        boolean recoveredFromBackup,
        boolean resetToDefaults,
        boolean migrated,
        String diagnosticMessage
) {
    public static <T> LoadResult<T> ok(T value, boolean migrated, String diagnosticMessage) {
        return new LoadResult<>(value, false, false, migrated, diagnosticMessage);
    }

    public static <T> LoadResult<T> recovered(T value, String diagnosticMessage) {
        return new LoadResult<>(value, true, false, false, diagnosticMessage);
    }

    public static <T> LoadResult<T> defaults(T value, String diagnosticMessage) {
        return new LoadResult<>(value, false, true, false, diagnosticMessage);
    }
}

package tasfiq.syxlorstudio.friendshield.service;

/**
 * Outcome wrapper for application service operations.
 */
public record ServiceResult<T>(
        boolean success,
        boolean conflict,
        T value,
        String message
) {
    public static <T> ServiceResult<T> ok(T value, String message) {
        return new ServiceResult<>(true, false, value, message);
    }

    public static <T> ServiceResult<T> error(String message) {
        return new ServiceResult<>(false, false, null, message);
    }

    public static <T> ServiceResult<T> conflict(T existing, String message) {
        return new ServiceResult<>(false, true, existing, message);
    }
}

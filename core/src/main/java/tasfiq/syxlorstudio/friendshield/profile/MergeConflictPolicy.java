package tasfiq.syxlorstudio.friendshield.profile;

/**
 * Conflict resolution rule during profile merge.
 */
public enum MergeConflictPolicy {
    /**
     * Keep the local user's existing custom settings and scope when a conflict is detected.
     */
    KEEP_EXISTING,
    /**
     * Apply the incoming profile's settings and scope for conflicting records.
     */
    PREFER_INCOMING
}

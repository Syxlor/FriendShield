package tasfiq.syxlorstudio.friendshield.model;

/**
 * Scope controlling where a friend record is active.
 */
public enum FriendScopeType {
    /**
     * Active across all servers where the friend's identity is reliably verified.
     */
    GLOBAL,
    /**
     * Active only when connected to one of the record's bound server identities.
     */
    SERVER_ONLY
}

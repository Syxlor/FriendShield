package tasfiq.syxlorstudio.friendshield.core;

import tasfiq.syxlorstudio.friendshield.model.FriendRecord;

/**
 * Result of resolving an observed player against indexed friend records.
 */
public final class IdentityMatchResult {
    public enum Status {
        MATCHED,
        NO_MATCH,
        UNRESOLVED,
        AMBIGUOUS
    }

    private static final IdentityMatchResult NO_MATCH = new IdentityMatchResult(Status.NO_MATCH, null, "No matching friend record");

    private final Status status;
    private final FriendRecord matchedFriend;
    private final String detail;

    public IdentityMatchResult(Status status, FriendRecord matchedFriend, String detail) {
        this.status = status;
        this.matchedFriend = matchedFriend;
        this.detail = detail;
    }

    public static IdentityMatchResult noMatch() {
        return NO_MATCH;
    }

    public static IdentityMatchResult matched(FriendRecord record, String detail) {
        return new IdentityMatchResult(Status.MATCHED, record, detail);
    }

    public static IdentityMatchResult unresolved(String detail) {
        return new IdentityMatchResult(Status.UNRESOLVED, null, detail);
    }

    public static IdentityMatchResult ambiguous(String detail) {
        return new IdentityMatchResult(Status.AMBIGUOUS, null, detail);
    }

    public Status status() {
        return status;
    }

    public FriendRecord matchedFriend() {
        return matchedFriend;
    }

    public String detail() {
        return detail;
    }
}

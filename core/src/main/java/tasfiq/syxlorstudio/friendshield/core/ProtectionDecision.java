package tasfiq.syxlorstudio.friendshield.core;

import tasfiq.syxlorstudio.friendshield.model.FriendRecord;

/**
 * Explicit outcome of a protection check.
 */
public final class ProtectionDecision {
    public enum Outcome {
        ALLOW,
        BLOCK
    }

    public enum Reason {
        MASTER_DISABLED,
        ATTACK_PROTECTION_DISABLED,
        PROJECTILE_PROTECTION_DISABLED,
        NOT_A_PLAYER,
        SELF_TARGET,
        NO_TARGET,
        IDENTITY_UNRESOLVED,
        IDENTITY_AMBIGUOUS,
        NOT_A_FRIEND,
        SCOPE_MISMATCH,
        FRIEND_PROTECTION_DISABLED,
        PROTECTED_FRIEND
    }

    private static final ProtectionDecision ALLOW_MASTER_DISABLED =
            new ProtectionDecision(Outcome.ALLOW, Reason.MASTER_DISABLED, null, null);
    private static final ProtectionDecision ALLOW_ATTACK_DISABLED =
            new ProtectionDecision(Outcome.ALLOW, Reason.ATTACK_PROTECTION_DISABLED, null, null);
    private static final ProtectionDecision ALLOW_PROJECTILE_DISABLED =
            new ProtectionDecision(Outcome.ALLOW, Reason.PROJECTILE_PROTECTION_DISABLED, null, null);
    private static final ProtectionDecision ALLOW_NOT_PLAYER =
            new ProtectionDecision(Outcome.ALLOW, Reason.NOT_A_PLAYER, null, null);
    private static final ProtectionDecision ALLOW_SELF =
            new ProtectionDecision(Outcome.ALLOW, Reason.SELF_TARGET, null, null);
    private static final ProtectionDecision ALLOW_NO_TARGET =
            new ProtectionDecision(Outcome.ALLOW, Reason.NO_TARGET, null, null);
    private static final ProtectionDecision ALLOW_NOT_FRIEND =
            new ProtectionDecision(Outcome.ALLOW, Reason.NOT_A_FRIEND, null, null);

    private final Outcome outcome;
    private final Reason reason;
    private final FriendRecord matchedFriend;
    private final String diagnosticMessage;

    private ProtectionDecision(Outcome outcome, Reason reason, FriendRecord matchedFriend, String diagnosticMessage) {
        this.outcome = outcome;
        this.reason = reason;
        this.matchedFriend = matchedFriend;
        this.diagnosticMessage = diagnosticMessage;
    }

    public static ProtectionDecision allow(Reason reason) {
        return switch (reason) {
            case MASTER_DISABLED -> ALLOW_MASTER_DISABLED;
            case ATTACK_PROTECTION_DISABLED -> ALLOW_ATTACK_DISABLED;
            case PROJECTILE_PROTECTION_DISABLED -> ALLOW_PROJECTILE_DISABLED;
            case NOT_A_PLAYER -> ALLOW_NOT_PLAYER;
            case SELF_TARGET -> ALLOW_SELF;
            case NO_TARGET -> ALLOW_NO_TARGET;
            case NOT_A_FRIEND -> ALLOW_NOT_FRIEND;
            default -> new ProtectionDecision(Outcome.ALLOW, reason, null, null);
        };
    }

    public static ProtectionDecision allow(Reason reason, FriendRecord matchedFriend, String diagnosticMessage) {
        return new ProtectionDecision(Outcome.ALLOW, reason, matchedFriend, diagnosticMessage);
    }

    public static ProtectionDecision block(FriendRecord matchedFriend) {
        return new ProtectionDecision(Outcome.BLOCK, Reason.PROTECTED_FRIEND, matchedFriend, null);
    }

    public Outcome outcome() {
        return outcome;
    }

    public boolean isBlocked() {
        return outcome == Outcome.BLOCK;
    }

    public Reason reason() {
        return reason;
    }

    public FriendRecord matchedFriend() {
        return matchedFriend;
    }

    public String diagnosticMessage() {
        return diagnosticMessage;
    }
}

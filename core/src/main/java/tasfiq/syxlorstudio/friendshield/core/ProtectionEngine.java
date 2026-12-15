package tasfiq.syxlorstudio.friendshield.core;

import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;

/**
 * Pure, deterministic, hot-path protection decision engine.
 */
public final class ProtectionEngine {
    private ProtectionEngine() {
    }

    public static ProtectionDecision evaluateMelee(
            GlobalSettings settings,
            FriendIndex index,
            ServerContext serverContext,
            ObservedPlayer target,
            boolean isPlayerEntity,
            boolean isSelf
    ) {
        if (settings == null || !settings.masterEnabled()) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.MASTER_DISABLED);
        }
        if (!settings.attackProtectionEnabled()) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.ATTACK_PROTECTION_DISABLED);
        }
        return evaluateTarget(index, serverContext, target, isPlayerEntity, isSelf);
    }

    public static ProtectionDecision evaluateProjectile(
            GlobalSettings settings,
            FriendIndex index,
            ServerContext serverContext,
            ObservedPlayer target,
            boolean isPlayerEntity,
            boolean isSelf
    ) {
        if (settings == null || !settings.masterEnabled()) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.MASTER_DISABLED);
        }
        if (!settings.projectileProtectionEnabled()) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.PROJECTILE_PROTECTION_DISABLED);
        }
        return evaluateTarget(index, serverContext, target, isPlayerEntity, isSelf);
    }

    private static ProtectionDecision evaluateTarget(
            FriendIndex index,
            ServerContext serverContext,
            ObservedPlayer target,
            boolean isPlayerEntity,
            boolean isSelf
    ) {
        if (target == null) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.NO_TARGET);
        }
        if (!isPlayerEntity) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.NOT_A_PLAYER);
        }
        if (isSelf) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.SELF_TARGET);
        }

        IdentityMatchResult match = IdentityResolver.resolve(index, target, serverContext);
        return switch (match.status()) {
            case NO_MATCH -> ProtectionDecision.allow(ProtectionDecision.Reason.NOT_A_FRIEND);
            case UNRESOLVED -> ProtectionDecision.allow(ProtectionDecision.Reason.IDENTITY_UNRESOLVED, null, match.detail());
            case AMBIGUOUS -> ProtectionDecision.allow(ProtectionDecision.Reason.IDENTITY_AMBIGUOUS, null, match.detail());
            case MATCHED -> evaluateMatchedFriend(match.matchedFriend(), serverContext);
        };
    }

    private static ProtectionDecision evaluateMatchedFriend(FriendRecord friend, ServerContext serverContext) {
        ServerContext ctx = serverContext == null ? ServerContext.disconnected() : serverContext;
        if (friend.identity().kind() == IdentityKind.OFFLINE_UUID
                || friend.identity().kind() == IdentityKind.USERNAME_FALLBACK) {
            if (!ctx.isConnected()) {
                return ProtectionDecision.allow(ProtectionDecision.Reason.SCOPE_MISMATCH, friend, "No active server context");
            }
            String boundKey = friend.identity().boundServerKey();
            boolean matchesBound = boundKey != null && ctx.matches(boundKey);
            boolean matchesScope = friend.scope().matches(ctx.effectiveBindingKeys());
            if (!matchesBound && !matchesScope) {
                return ProtectionDecision.allow(ProtectionDecision.Reason.SCOPE_MISMATCH, friend, "Server-scoped identity mismatch");
            }
        }
        if (!friend.scope().matches(ctx.effectiveBindingKeys())) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.SCOPE_MISMATCH, friend, "Friend scope does not match current server");
        }
        if (!friend.settings().protectionEnabled()) {
            return ProtectionDecision.allow(ProtectionDecision.Reason.FRIEND_PROTECTION_DISABLED, friend, null);
        }
        return ProtectionDecision.block(friend);
    }
}

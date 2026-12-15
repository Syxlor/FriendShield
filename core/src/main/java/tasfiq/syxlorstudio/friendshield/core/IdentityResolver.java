package tasfiq.syxlorstudio.friendshield.core;

import tasfiq.syxlorstudio.friendshield.model.FriendIdentity;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;

import java.util.List;
import java.util.UUID;

/**
 * Conservative, fail-open identity resolution against an indexed friend snapshot.
 * Designed to avoid allocations on common non-friend lookups.
 */
public final class IdentityResolver {
    private IdentityResolver() {
    }

    public static IdentityMatchResult resolve(FriendIndex index, ObservedPlayer observed, ServerContext serverContext) {
        if (index == null || observed == null) {
            return IdentityMatchResult.noMatch();
        }
        ServerContext ctx = serverContext == null ? ServerContext.disconnected() : serverContext;

        UUID observedUuid = observed.uuid();
        if (observedUuid != null) {
            List<FriendRecord> uuidCandidates = index.findByUuid(observedUuid);
            if (!uuidCandidates.isEmpty()) {
                return resolveUuidCandidates(uuidCandidates, observed, ctx);
            }
        }

        String username = observed.username();
        if (username.isEmpty()) {
            return IdentityMatchResult.noMatch();
        }

        List<FriendRecord> nameCandidates = index.findByUsername(username);
        if (nameCandidates.isEmpty()) {
            return IdentityMatchResult.noMatch();
        }

        return resolveUsernameCandidates(nameCandidates, observed, ctx);
    }

    private static IdentityMatchResult resolveUuidCandidates(
            List<FriendRecord> candidates,
            ObservedPlayer observed,
            ServerContext ctx
    ) {
        FriendRecord applicableMatch = null;
        int applicableCount = 0;
        FriendRecord nonApplicableMatch = null;
        boolean sawUnverifiedOfflineMismatch = false;

        for (FriendRecord record : candidates) {
            FriendIdentity id = record.identity();
            if (id.kind() == IdentityKind.AUTHENTICATED_UUID) {
                if (!observed.authenticatedUuid()) {
                    sawUnverifiedOfflineMismatch = true;
                    continue;
                }
                if (record.scope().matches(ctx.effectiveBindingKeys())) {
                    applicableMatch = record;
                    applicableCount++;
                } else if (nonApplicableMatch == null) {
                    nonApplicableMatch = record;
                }
            } else if (id.kind() == IdentityKind.OFFLINE_UUID) {
                if (!isOfflineIdentityValidInContext(record, ctx)) {
                    if (nonApplicableMatch == null) {
                        nonApplicableMatch = record;
                    }
                    continue;
                }
                if (record.scope().matches(ctx.effectiveBindingKeys())) {
                    applicableMatch = record;
                    applicableCount++;
                } else if (nonApplicableMatch == null) {
                    nonApplicableMatch = record;
                }
            }
        }

        if (applicableCount > 1) {
            return IdentityMatchResult.ambiguous("Multiple active friend records match UUID " + observed.uuid());
        }
        if (applicableCount == 1) {
            return IdentityMatchResult.matched(applicableMatch, "Matched by UUID");
        }
        if (nonApplicableMatch != null) {
            return IdentityMatchResult.matched(nonApplicableMatch, "Matched UUID outside active server scope");
        }
        if (sawUnverifiedOfflineMismatch) {
            return IdentityMatchResult.unresolved("Observed player UUID is not authenticated for global friend match");
        }
        return IdentityMatchResult.noMatch();
    }

    private static IdentityMatchResult resolveUsernameCandidates(
            List<FriendRecord> candidates,
            ObservedPlayer observed,
            ServerContext ctx
    ) {
        FriendRecord fallbackMatch = null;
        int fallbackCount = 0;
        FriendRecord outOfScopeFallback = null;
        boolean sawUnresolved = false;
        boolean sawAuthenticatedMismatch = false;

        for (FriendRecord record : candidates) {
            IdentityKind kind = record.identity().kind();
            if (kind == IdentityKind.USERNAME_FALLBACK) {
                if (isUsernameFallbackAllowedInContext(record, ctx)) {
                    fallbackMatch = record;
                    fallbackCount++;
                } else if (outOfScopeFallback == null) {
                    outOfScopeFallback = record;
                }
            } else if (kind == IdentityKind.UNRESOLVED) {
                sawUnresolved = true;
            } else if (kind == IdentityKind.AUTHENTICATED_UUID) {
                // Never match an authenticated-UUID friend by username alone when UUID did not match.
                sawAuthenticatedMismatch = true;
            } else if (kind == IdentityKind.OFFLINE_UUID && observed.uuid() == null) {
                sawUnresolved = true;
            }
        }

        if (fallbackCount > 1) {
            return IdentityMatchResult.ambiguous("Multiple username fallback records match " + observed.username());
        }
        if (fallbackCount == 1) {
            return IdentityMatchResult.matched(fallbackMatch, "Matched by server-scoped username fallback");
        }
        if (outOfScopeFallback != null) {
            return IdentityMatchResult.matched(outOfScopeFallback, "Matched fallback username outside bound server");
        }
        if (sawUnresolved) {
            return IdentityMatchResult.unresolved("Friend identity for " + observed.username() + " is unresolved");
        }
        if (sawAuthenticatedMismatch) {
            return IdentityMatchResult.unresolved("Username matches an authenticated friend whose UUID did not match");
        }
        return IdentityMatchResult.noMatch();
    }

    private static boolean isOfflineIdentityValidInContext(FriendRecord record, ServerContext ctx) {
        if (!ctx.isConnected()) {
            return false;
        }
        String boundKey = record.identity().boundServerKey();
        if (boundKey != null && ctx.matches(boundKey)) {
            return true;
        }
        return record.scope().type() == FriendScopeType.SERVER_ONLY
                && record.scope().matches(ctx.effectiveBindingKeys());
    }

    private static boolean isUsernameFallbackAllowedInContext(FriendRecord record, ServerContext ctx) {
        if (!ctx.isConnected()) {
            return false;
        }
        String boundKey = record.identity().boundServerKey();
        if (boundKey != null && !ctx.matches(boundKey) && !record.scope().matches(ctx.effectiveBindingKeys())) {
            return false;
        }
        return record.scope().type() == FriendScopeType.SERVER_ONLY
                ? record.scope().matches(ctx.effectiveBindingKeys())
                : (boundKey != null && ctx.matches(boundKey));
    }
}

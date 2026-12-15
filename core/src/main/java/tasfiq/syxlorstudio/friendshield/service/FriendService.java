package tasfiq.syxlorstudio.friendshield.service;

import tasfiq.syxlorstudio.friendshield.core.FriendIndex;
import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendIdentity;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScope;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.FriendSettings;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;
import tasfiq.syxlorstudio.friendshield.storage.JsonFriendsRepository;
import tasfiq.syxlorstudio.friendshield.storage.LoadResult;
import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.UnaryOperator;

/**
 * Single source of truth for friend records, identity promotion, server scope bindings, and indexed hot-path snapshots.
 */
public final class FriendService {
    private static final Logger LOGGER = LoggerFactory.getLogger("FriendShield/Friends");
    private static final int MAX_UNDO_STACK = 10;

    private final JsonFriendsRepository repository;
    private final SettingsService settingsService;
    private final Object lock = new Object();
    private final List<FriendRecord> friends = new ArrayList<>();
    private final Deque<FriendRecord> undoStack = new ArrayDeque<>();
    private final List<Runnable> changeListeners = new CopyOnWriteArrayList<>();

    private volatile FriendIndex indexSnapshot = FriendIndex.empty();
    private volatile ServerContext serverContext = ServerContext.disconnected();
    private volatile String lastLoadDiagnostic;

    public FriendService(JsonFriendsRepository repository, SettingsService settingsService) {
        this.repository = repository;
        this.settingsService = settingsService;
        if (settingsService != null) {
            settingsService.addListener(ignored -> refreshServerContextAliases());
        }
    }

    public LoadResult<List<FriendRecord>> load() {
        synchronized (lock) {
            LoadResult<List<FriendRecord>> result = repository.load();
            friends.clear();
            friends.addAll(result.value());
            rebuildIndex();
            this.lastLoadDiagnostic = result.diagnosticMessage();
            notifyListeners();
            return result;
        }
    }

    public FriendIndex getIndexSnapshot() {
        return indexSnapshot;
    }

    public List<FriendRecord> listAll() {
        return indexSnapshot.allFriends();
    }

    public ServerContext currentServerContext() {
        return serverContext;
    }

    public String lastLoadDiagnostic() {
        return lastLoadDiagnostic;
    }

    public boolean hasUndoableRemoval() {
        synchronized (lock) {
            return !undoStack.isEmpty();
        }
    }

    public void addChangeListener(Runnable listener) {
        changeListeners.add(listener);
    }

    public void updateServerContext(ServerContext.Mode mode, String rawKey, String displayName, boolean onlineModeLikely) {
        if (mode == null || mode == ServerContext.Mode.NONE || rawKey == null || rawKey.isBlank()) {
            this.serverContext = ServerContext.disconnected();
            return;
        }
        String normalizedKey = FriendValidator.normalizeServerKey(rawKey);
        Set<String> aliases = settingsService != null ? settingsService.expandServerAliases(normalizedKey) : Set.of(normalizedKey);
        this.serverContext = new ServerContext(mode, normalizedKey, displayName, onlineModeLikely, aliases);
    }

    public void clearServerContext() {
        this.serverContext = ServerContext.disconnected();
    }

    private void refreshServerContextAliases() {
        ServerContext current = this.serverContext;
        if (current != null && current.isConnected()) {
            Set<String> aliases = settingsService.expandServerAliases(current.normalizedKey());
            this.serverContext = new ServerContext(
                    current.mode(),
                    current.normalizedKey(),
                    current.displayName(),
                    current.onlineModeLikely(),
                    aliases
            );
        }
    }

    /**
     * Quick-add supporting either a Minecraft IGN or a dashed/undashed UUID.
     */
    public ServiceResult<FriendRecord> addFriendByIgnOrUuid(
            String rawInput,
            ObservedPlayer observedOnline,
            FriendScopeType requestedScopeType,
            ServerContext ctx
    ) {
        if (rawInput == null || rawInput.isBlank()) {
            return ServiceResult.error("Enter a Minecraft IGN or UUID");
        }
        String trimmed = rawInput.trim();
        try {
            UUID parsedUuid = FriendValidator.parseUuid(trimmed);
            if (observedOnline != null && observedOnline.uuid() != null && !observedOnline.username().isBlank()) {
                return addFriend(observedOnline.username(), observedOnline, requestedScopeType, ctx, false);
            }
            if (parsedUuid.version() != 4) {
                return ServiceResult.error("Offline/non-v4 UUIDs can only be added while the player is online on the target server");
            }
            String shortTag = parsedUuid.toString().substring(0, 8);
            String placeholderUser = "Player_" + shortTag;
            ObservedPlayer syntheticAuth = new ObservedPlayer(parsedUuid, placeholderUser, true);
            return addFriend(placeholderUser, syntheticAuth, requestedScopeType, ctx, false);
        } catch (IllegalArgumentException ignored) {
            return addFriend(trimmed, observedOnline, requestedScopeType, ctx, false);
        }
    }

    public ServiceResult<FriendRecord> addFriend(
            String rawUsername,
            ObservedPlayer observedOnline,
            FriendScopeType requestedScopeType,
            ServerContext ctx,
            boolean allowUsernameFallback
    ) {
        String username;
        try {
            username = FriendValidator.validateUsername(rawUsername);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }

        FriendScopeType scopeType = requestedScopeType == null ? FriendScopeType.GLOBAL : requestedScopeType;
        ServerContext activeCtx = ctx == null ? ServerContext.disconnected() : ctx;

        synchronized (lock) {
            if (scopeType == FriendScopeType.SERVER_ONLY && !activeCtx.isConnected()) {
                return ServiceResult.error("Cannot create a server-only friend while disconnected from a world or server");
            }

            long now = System.currentTimeMillis();

            // Duplicate check by observed UUID first
            if (observedOnline != null && observedOnline.uuid() != null) {
                List<FriendRecord> sameUuid = indexSnapshot.findByUuid(observedOnline.uuid());
                if (!sameUuid.isEmpty()) {
                    FriendRecord existing = sameUuid.get(0);
                    return ServiceResult.conflict(
                            existing,
                            "Friend '" + existing.displayName() + "' is already registered with this UUID (" + existing.identity().kind() + ")"
                    );
                }
            }

            // Duplicate / conflict check by username
            List<FriendRecord> sameName = indexSnapshot.findByUsername(username);
            for (FriendRecord existing : sameName) {
                if (existing.identity().kind() == IdentityKind.UNRESOLVED && observedOnline != null && observedOnline.uuid() != null) {
                    // Promote existing unresolved record while preserving user settings
                    FriendRecord promoted = promoteIdentity(existing, observedOnline, activeCtx, now);
                    return replaceRecordAndSave(existing.recordId(), promoted,
                            "Resolved existing pending friend '" + promoted.displayName() + "' as " + promoted.identity().kind());
                }
                if (existing.identity().kind() == IdentityKind.AUTHENTICATED_UUID && observedOnline == null) {
                    return ServiceResult.conflict(
                            existing,
                            "An authenticated friend named '" + existing.displayName() + "' already exists; refusing to overwrite or duplicate"
                    );
                }
                if (existing.scope().type() == FriendScopeType.GLOBAL
                        || (activeCtx.isConnected() && existing.scope().matches(activeCtx.effectiveBindingKeys()))) {
                    return ServiceResult.conflict(
                            existing,
                            "Friend '" + existing.displayName() + "' is already in your list for this scope"
                    );
                }
            }

            FriendIdentity identity;
            FriendScope scope;
            String note;

            if (observedOnline != null && observedOnline.uuid() != null) {
                if (observedOnline.authenticatedUuid()) {
                    identity = FriendIdentity.authenticated(observedOnline.uuid(), username, List.of());
                    scope = scopeType == FriendScopeType.SERVER_ONLY
                            ? FriendScope.serverOnly(Set.of(activeCtx.normalizedKey()))
                            : FriendScope.global();
                    note = "Added verified friend '" + username + "' (" + scope.type() + ")";
                } else {
                    if (!activeCtx.isConnected()) {
                        return ServiceResult.error("Offline-mode identity requires an active server or world context");
                    }
                    identity = FriendIdentity.offline(observedOnline.uuid(), username, activeCtx.normalizedKey(), List.of());
                    scope = FriendScope.serverOnly(Set.of(activeCtx.normalizedKey()));
                    note = "Added offline-mode friend '" + username + "' bound to " + activeCtx.normalizedKey();
                }
            } else if (allowUsernameFallback) {
                if (!activeCtx.isConnected()) {
                    return ServiceResult.error("Username fallback requires an active server or world context");
                }
                identity = FriendIdentity.usernameFallback(username, activeCtx.normalizedKey(), List.of());
                scope = FriendScope.serverOnly(Set.of(activeCtx.normalizedKey()));
                note = "Added server-scoped username fallback for '" + username + "' on " + activeCtx.normalizedKey();
            } else {
                identity = FriendIdentity.unresolved(username, List.of());
                scope = scopeType == FriendScopeType.SERVER_ONLY
                        ? FriendScope.serverOnly(Set.of(activeCtx.normalizedKey()))
                        : FriendScope.global();
                note = "Added pending friend '" + username + "' (unresolved until encountered online; attacks will not block yet)";
            }

            FriendRecord created = FriendRecord.createNew(username, identity, scope, FriendSettings.defaults(), now);
            List<FriendRecord> next = new ArrayList<>(friends);
            next.add(created);
            if (!persistFriends(next)) {
                return ServiceResult.error("Failed to save friends.json");
            }
            return ServiceResult.ok(created, note);
        }
    }

    public ServiceResult<FriendRecord> removeFriend(UUID recordId) {
        if (recordId == null) {
            return ServiceResult.error("Friend ID is required");
        }
        synchronized (lock) {
            List<FriendRecord> next = new ArrayList<>(friends.size());
            FriendRecord removed = null;
            for (FriendRecord r : friends) {
                if (r.recordId().equals(recordId)) {
                    removed = r;
                } else {
                    next.add(r);
                }
            }
            if (removed == null) {
                return ServiceResult.error("Friend not found");
            }
            if (!persistFriends(next)) {
                return ServiceResult.error("Failed to save friends.json");
            }
            undoStack.push(removed);
            while (undoStack.size() > MAX_UNDO_STACK) {
                undoStack.removeLast();
            }
            return ServiceResult.ok(removed, "Removed friend '" + removed.displayName() + "'");
        }
    }

    public ServiceResult<FriendRecord> undoLastRemoval() {
        synchronized (lock) {
            if (undoStack.isEmpty()) {
                return ServiceResult.error("Nothing to undo");
            }
            FriendRecord candidate = undoStack.peek();
            if (indexSnapshot.findByRecordId(candidate.recordId()) != null) {
                undoStack.pop();
                return ServiceResult.error("Friend is already restored");
            }
            List<FriendRecord> next = new ArrayList<>(friends);
            next.add(candidate);
            if (!persistFriends(next)) {
                return ServiceResult.error("Failed to restore friend");
            }
            undoStack.pop();
            return ServiceResult.ok(candidate, "Restored friend '" + candidate.displayName() + "'");
        }
    }

    public ServiceResult<FriendRecord> findByQuery(String query) {
        if (query == null || query.isBlank()) {
            return ServiceResult.error("Friend name or ID cannot be empty");
        }
        String trimmed = query.trim();
        FriendIndex idx = indexSnapshot;

        try {
            UUID id = FriendValidator.parseUuid(trimmed);
            FriendRecord byRecord = idx.findByRecordId(id);
            if (byRecord != null) {
                return ServiceResult.ok(byRecord, "Found by record ID");
            }
            List<FriendRecord> byPlayerUuid = idx.findByUuid(id);
            if (byPlayerUuid.size() == 1) {
                return ServiceResult.ok(byPlayerUuid.get(0), "Found by player UUID");
            }
            if (byPlayerUuid.size() > 1) {
                return ServiceResult.conflict(byPlayerUuid.get(0), "Multiple records share UUID " + id);
            }
        } catch (IllegalArgumentException ignored) {
            // Query is a name/displayName
        }

        List<FriendRecord> byUsername = idx.findByUsername(trimmed);
        if (byUsername.size() == 1) {
            return ServiceResult.ok(byUsername.get(0), "Found by username");
        }
        if (byUsername.size() > 1) {
            return ServiceResult.conflict(byUsername.get(0),
                    "Multiple friend records match '" + trimmed + "'. Use record ID or GUI to select one.");
        }

        List<FriendRecord> byDisplay = new ArrayList<>();
        for (FriendRecord record : idx.allFriends()) {
            if (record.displayName().equalsIgnoreCase(trimmed)) {
                byDisplay.add(record);
            }
        }
        if (byDisplay.size() == 1) {
            return ServiceResult.ok(byDisplay.get(0), "Found by display name");
        }
        if (byDisplay.size() > 1) {
            return ServiceResult.conflict(byDisplay.get(0), "Multiple friends have display name '" + trimmed + "'");
        }
        return ServiceResult.error("No friend found matching '" + trimmed + "'");
    }

    public List<FriendRecord> search(String query, FriendScopeType scopeFilter) {
        String lower = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<FriendRecord> all = indexSnapshot.allFriends();
        List<FriendRecord> matches = new ArrayList<>(all.size());
        for (FriendRecord record : all) {
            if (scopeFilter != null && record.scope().type() != scopeFilter) {
                continue;
            }
            if (lower.isEmpty() || matchesSearch(record, lower)) {
                matches.add(record);
            }
        }
        return matches;
    }

    private static boolean matchesSearch(FriendRecord record, String lowerQuery) {
        if (record.displayName().toLowerCase(Locale.ROOT).contains(lowerQuery)) {
            return true;
        }
        if (record.identity().lowerPrimaryUsername().contains(lowerQuery)) {
            return true;
        }
        for (String alias : record.identity().aliases()) {
            if (alias.toLowerCase(Locale.ROOT).contains(lowerQuery)) {
                return true;
            }
        }
        return record.identity().uuid() != null
                && record.identity().uuid().toString().toLowerCase(Locale.ROOT).contains(lowerQuery);
    }

    public ServiceResult<FriendRecord> setProtectionEnabled(UUID recordId, boolean enabled) {
        return mutateRecord(recordId,
                r -> r.withSettings(r.settings().withProtectionEnabled(enabled), System.currentTimeMillis()),
                "Protection " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<FriendRecord> toggleProtectionEnabled(UUID recordId) {
        FriendRecord existing = indexSnapshot.findByRecordId(recordId);
        if (existing == null) {
            return ServiceResult.error("Friend not found");
        }
        return setProtectionEnabled(recordId, !existing.settings().protectionEnabled());
    }

    public ServiceResult<FriendRecord> setGlowEnabled(UUID recordId, boolean enabled) {
        return mutateRecord(recordId,
                r -> r.withSettings(r.settings().withGlowEnabled(enabled), System.currentTimeMillis()),
                "Glow " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<FriendRecord> toggleGlowEnabled(UUID recordId) {
        FriendRecord existing = indexSnapshot.findByRecordId(recordId);
        if (existing == null) {
            return ServiceResult.error("Friend not found");
        }
        return setGlowEnabled(recordId, !existing.settings().glowEnabled());
    }

    public ServiceResult<FriendRecord> setNameTagEnabled(UUID recordId, boolean enabled) {
        return mutateRecord(recordId,
                r -> r.withSettings(r.settings().withNameTagEnabled(enabled), System.currentTimeMillis()),
                "Custom name tag " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<FriendRecord> toggleNameTagEnabled(UUID recordId) {
        FriendRecord existing = indexSnapshot.findByRecordId(recordId);
        if (existing == null) {
            return ServiceResult.error("Friend not found");
        }
        return setNameTagEnabled(recordId, !existing.settings().nameTagEnabled());
    }

    public ServiceResult<FriendRecord> setNameTagColor(UUID recordId, String rawHexColor) {
        String normalized;
        try {
            normalized = FriendValidator.normalizeHexColor(rawHexColor);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }
        return mutateRecord(recordId,
                r -> r.withSettings(r.settings().withNameTagColor(normalized), System.currentTimeMillis()),
                "Name-tag color set to " + normalized);
    }

    public ServiceResult<FriendRecord> setScopeGlobal(UUID recordId) {
        FriendRecord existing = indexSnapshot.findByRecordId(recordId);
        if (existing == null) {
            return ServiceResult.error("Friend not found");
        }
        if (existing.identity().isServerScopedIdentity()) {
            return ServiceResult.error("Offline-mode and username-fallback identities cannot be promoted to GLOBAL without a verified UUID");
        }
        return mutateRecord(recordId,
                r -> r.withScope(FriendScope.global(), System.currentTimeMillis()),
                "Scope set to GLOBAL");
    }

    public ServiceResult<FriendRecord> setScopeServerOnly(UUID recordId, ServerContext ctx) {
        FriendRecord existing = indexSnapshot.findByRecordId(recordId);
        if (existing == null) {
            return ServiceResult.error("Friend not found");
        }
        Set<String> bindings = new LinkedHashSet<>(existing.scope().serverBindings());
        if (ctx != null && ctx.isConnected()) {
            bindings.add(ctx.normalizedKey());
        }
        if (existing.identity().boundServerKey() != null) {
            bindings.add(existing.identity().boundServerKey());
        }
        return mutateRecord(recordId,
                r -> r.withScope(FriendScope.serverOnly(bindings), System.currentTimeMillis()),
                "Scope set to SERVER_ONLY");
    }

    public ServiceResult<FriendRecord> addServerBinding(UUID recordId, String rawServerKey) {
        String normalized;
        try {
            normalized = FriendValidator.normalizeServerKey(rawServerKey);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }
        return mutateRecord(recordId, r -> {
            Set<String> bindings = new LinkedHashSet<>(r.scope().serverBindings());
            bindings.add(normalized);
            return r.withScope(FriendScope.serverOnly(bindings), System.currentTimeMillis());
        }, "Bound server " + normalized);
    }

    public ServiceResult<FriendRecord> removeServerBinding(UUID recordId, String rawServerKey) {
        String normalized;
        try {
            normalized = FriendValidator.normalizeServerKey(rawServerKey);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }
        return mutateRecord(recordId, r -> {
            Set<String> bindings = new LinkedHashSet<>(r.scope().serverBindings());
            bindings.remove(normalized);
            return r.withScope(new FriendScope(r.scope().type(), bindings), System.currentTimeMillis());
        }, "Removed server binding " + normalized);
    }

    public ServiceResult<FriendRecord> setDisplayName(UUID recordId, String rawDisplayName) {
        String normalized;
        try {
            normalized = FriendValidator.validateDisplayName(rawDisplayName);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }
        return mutateRecord(recordId,
                r -> r.withDisplayName(normalized, System.currentTimeMillis()),
                "Updated display name to '" + normalized + "'");
    }

    /**
     * Resolves pending/unresolved friends and updates username history when a player is observed in-game.
     * Uses O(1) index checks and only locks/saves when an actual update occurs.
     */
    public void onObservedPlayer(ObservedPlayer observed, ServerContext ctx) {
        if (observed == null || observed.username().isEmpty()) {
            return;
        }
        FriendIndex snap = indexSnapshot;
        boolean needsCheck = false;

        if (observed.uuid() != null) {
            for (FriendRecord rec : snap.findByUuid(observed.uuid())) {
                if (rec.identity().kind() == IdentityKind.AUTHENTICATED_UUID
                        && observed.authenticatedUuid()
                        && !rec.identity().primaryUsername().equalsIgnoreCase(observed.username())) {
                    needsCheck = true;
                    break;
                }
            }
        }
        if (!needsCheck) {
            for (FriendRecord rec : snap.findByUsername(observed.username())) {
                if (rec.identity().kind() == IdentityKind.UNRESOLVED && observed.uuid() != null) {
                    needsCheck = true;
                    break;
                }
            }
        }

        if (!needsCheck) {
            return;
        }

        synchronized (lock) {
            long now = System.currentTimeMillis();
            List<FriendRecord> next = new ArrayList<>(friends);
            boolean modified = false;

            for (int i = 0; i < next.size(); i++) {
                FriendRecord rec = next.get(i);
                if (observed.uuid() != null
                        && observed.uuid().equals(rec.identity().uuid())
                        && rec.identity().kind() == IdentityKind.AUTHENTICATED_UUID
                        && observed.authenticatedUuid()
                        && !rec.identity().primaryUsername().equalsIgnoreCase(observed.username())) {
                    List<String> aliases = new ArrayList<>(rec.identity().aliases());
                    aliases.add(rec.identity().primaryUsername());
                    List<String> normalizedAliases = FriendValidator.normalizeAliases(aliases, observed.username());
                    FriendIdentity nextId = FriendIdentity.authenticated(observed.uuid(), observed.username(), normalizedAliases);
                    next.set(i, rec.withIdentity(nextId, now));
                    modified = true;
                } else if (rec.identity().kind() == IdentityKind.UNRESOLVED
                        && rec.identity().lowerPrimaryUsername().equals(observed.username().toLowerCase(Locale.ROOT))
                        && observed.uuid() != null
                        && indexSnapshot.findByUuid(observed.uuid()).isEmpty()) {
                    FriendRecord promoted = promoteIdentity(rec, observed, ctx, now);
                    next.set(i, promoted);
                    modified = true;
                }
            }

            if (modified) {
                persistFriends(next);
            }
        }
    }

    public ServiceResult<List<FriendRecord>> replaceAll(List<FriendRecord> replacement, boolean createPreBackup) {
        synchronized (lock) {
            if (createPreBackup) {
                try {
                    repository.createManualBackup();
                } catch (IOException ex) {
                    return ServiceResult.error("Failed to create pre-import backup: " + ex.getMessage());
                }
            }
            if (!persistFriends(replacement)) {
                return ServiceResult.error("Failed to persist replaced friend list");
            }
            return ServiceResult.ok(indexSnapshot.allFriends(), "Updated friend list (" + replacement.size() + " friends)");
        }
    }

    private FriendRecord promoteIdentity(FriendRecord existing, ObservedPlayer observed, ServerContext ctx, long now) {
        if (observed.authenticatedUuid()) {
            FriendIdentity nextId = FriendIdentity.authenticated(
                    observed.uuid(),
                    observed.username(),
                    existing.identity().aliases()
            );
            return existing.withIdentity(nextId, now);
        }
        String boundKey = (ctx != null && ctx.isConnected()) ? ctx.normalizedKey() : existing.identity().boundServerKey();
        FriendIdentity nextId = FriendIdentity.offline(
                observed.uuid(),
                observed.username(),
                boundKey,
                existing.identity().aliases()
        );
        Set<String> bindings = new LinkedHashSet<>(existing.scope().serverBindings());
        if (boundKey != null) {
            bindings.add(boundKey);
        }
        FriendScope nextScope = FriendScope.serverOnly(bindings);
        return new FriendRecord(
                existing.schemaVersion(),
                existing.recordId(),
                existing.displayName(),
                nextId,
                nextScope,
                existing.settings(),
                existing.createdAtEpochMs(),
                now
        );
    }

    private ServiceResult<FriendRecord> mutateRecord(UUID recordId, UnaryOperator<FriendRecord> mutator, String actionMessage) {
        if (recordId == null) {
            return ServiceResult.error("Friend ID is required");
        }
        synchronized (lock) {
            List<FriendRecord> next = new ArrayList<>(friends.size());
            FriendRecord updated = null;
            for (FriendRecord r : friends) {
                if (r.recordId().equals(recordId)) {
                    updated = mutator.apply(r);
                    next.add(updated);
                } else {
                    next.add(r);
                }
            }
            if (updated == null) {
                return ServiceResult.error("Friend not found");
            }
            if (!persistFriends(next)) {
                return ServiceResult.error("Failed to save friends.json");
            }
            return ServiceResult.ok(updated, actionMessage + " for '" + updated.displayName() + "'");
        }
    }

    private ServiceResult<FriendRecord> replaceRecordAndSave(UUID recordId, FriendRecord replacement, String message) {
        List<FriendRecord> next = new ArrayList<>(friends.size());
        for (FriendRecord r : friends) {
            next.add(r.recordId().equals(recordId) ? replacement : r);
        }
        if (!persistFriends(next)) {
            return ServiceResult.error("Failed to save friends.json");
        }
        return ServiceResult.ok(replacement, message);
    }

    private boolean persistFriends(List<FriendRecord> next) {
        try {
            repository.save(next);
            friends.clear();
            friends.addAll(next);
            rebuildIndex();
            notifyListeners();
            return true;
        } catch (IOException ex) {
            LOGGER.error("Failed to save friends list: {}", ex.getMessage());
            return false;
        }
    }

    private void rebuildIndex() {
        this.indexSnapshot = FriendIndex.of(friends);
    }

    private void notifyListeners() {
        for (Runnable listener : changeListeners) {
            try {
                listener.run();
            } catch (RuntimeException ex) {
                LOGGER.warn("Friend change listener failed: {}", ex.getMessage());
            }
        }
    }
}

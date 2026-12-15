package tasfiq.syxlorstudio.friendshield.service;

import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.IdentityKind;
import tasfiq.syxlorstudio.friendshield.profile.MergeConflictPolicy;
import tasfiq.syxlorstudio.friendshield.profile.ProfileCodec;
import tasfiq.syxlorstudio.friendshield.profile.ProfileDocument;
import tasfiq.syxlorstudio.friendshield.profile.ProfileImportPreview;
import tasfiq.syxlorstudio.friendshield.profile.ProfileMergeConflict;
import tasfiq.syxlorstudio.friendshield.storage.AtomicFileStore;
import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Handles secure .fhprofile export, validation, preview, merge, and transactional replace.
 */
public final class ProfileService {
    private final FriendService friendService;
    private final SettingsService settingsService;
    private final Path importsDir;
    private final Path exportsDir;
    private final String minecraftVersion;

    public ProfileService(
            FriendService friendService,
            SettingsService settingsService,
            Path importsDir,
            Path exportsDir
    ) {
        this(friendService, settingsService, importsDir, exportsDir, "1.21.11");
    }

    public ProfileService(
            FriendService friendService,
            SettingsService settingsService,
            Path importsDir,
            Path exportsDir,
            String minecraftVersion
    ) {
        this.friendService = friendService;
        this.settingsService = settingsService;
        this.importsDir = importsDir.toAbsolutePath().normalize();
        this.exportsDir = exportsDir.toAbsolutePath().normalize();
        this.minecraftVersion = (minecraftVersion == null || minecraftVersion.isBlank()) ? "1.21.11" : minecraftVersion;
    }

    public Path importsDir() {
        return importsDir;
    }

    public Path exportsDir() {
        return exportsDir;
    }

    public List<String> listImportableFiles() {
        return listProfileFiles(importsDir);
    }

    public List<String> listExportedFiles() {
        return listProfileFiles(exportsDir);
    }

    public ServiceResult<Path> exportAll(
            String rawProfileName,
            String rawFileName,
            boolean includeUuids,
            boolean includeServerBindings,
            boolean includeGlobalSettings
    ) {
        return exportSelected(
                rawProfileName,
                rawFileName,
                friendService.listAll(),
                includeUuids,
                includeServerBindings,
                includeGlobalSettings
        );
    }

    public ServiceResult<Path> exportSelected(
            String rawProfileName,
            String rawFileName,
            List<FriendRecord> selectedFriends,
            boolean includeUuids,
            boolean includeServerBindings,
            boolean includeGlobalSettings
    ) {
        String profileName;
        String fileName;
        try {
            profileName = FriendValidator.validateDisplayName(rawProfileName);
            fileName = FriendValidator.normalizeProfileFileName(rawFileName);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }

        Path target;
        try {
            target = resolveSafeChild(exportsDir, fileName);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }

        GlobalSettings exportedSettings = includeGlobalSettings ? settingsService.snapshot() : null;
        ProfileDocument doc = new ProfileDocument(
                FriendShieldConstants.PROFILE_SCHEMA_VERSION,
                FriendShieldConstants.MOD_ID,
                minecraftVersion,
                System.currentTimeMillis(),
                profileName,
                includeServerBindings,
                includeUuids,
                includeGlobalSettings,
                exportedSettings,
                selectedFriends
        );

        try {
            String encoded = ProfileCodec.encode(doc);
            AtomicFileStore.writeUtf8(target, encoded);
            return ServiceResult.ok(target,
                    "Exported " + selectedFriends.size() + " friends to " + target.getFileName()
                            + " (UUIDs=" + includeUuids + ", serverBindings=" + includeServerBindings + ")");
        } catch (IOException ex) {
            return ServiceResult.error("Failed to export profile: " + ex.getMessage());
        }
    }

    public ServiceResult<ProfileImportPreview> previewImport(String rawFileName) {
        ServiceResult<ProfileDocument> loaded = readAndValidateProfile(rawFileName);
        if (!loaded.success()) {
            return ServiceResult.error(loaded.message());
        }
        ProfileImportPreview preview = buildPreview(friendService.listAll(), loaded.value());
        return ServiceResult.ok(preview, "Validated profile '" + loaded.value().profileName() + "'");
    }

    /**
     * Validates untrusted clipboard JSON via {@link ProfileCodec#decode(String)} and stages it safely into imports/.
     */
    public ServiceResult<String> stageValidatedClipboardImport(String rawJson) {
        if (rawJson == null || rawJson.isBlank()) {
            return ServiceResult.error("Clipboard is empty");
        }
        ProfileDocument doc;
        try {
            doc = ProfileCodec.decode(rawJson);
        } catch (Exception ex) {
            return ServiceResult.error("Clipboard does not contain a valid .fhprofile: " + ex.getMessage());
        }

        String sanitizedBase = doc.profileName().replaceAll("[^A-Za-z0-9_-]+", "_");
        if (sanitizedBase.isBlank()) {
            sanitizedBase = "clipboard_profile";
        }
        String fileName;
        Path target;
        try {
            fileName = FriendValidator.normalizeProfileFileName("clipboard_" + sanitizedBase);
            target = resolveSafeChild(importsDir, fileName);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }

        try {
            AtomicFileStore.writeUtf8(target, ProfileCodec.encode(doc));
            return ServiceResult.ok(fileName, "Staged clipboard profile '" + doc.profileName() + "' as " + fileName);
        } catch (IOException ex) {
            return ServiceResult.error("Failed to stage clipboard profile: " + ex.getMessage());
        }
    }

    public ServiceResult<ProfileImportPreview> importMerge(
            String rawFileName,
            MergeConflictPolicy policy,
            boolean applyGlobalSettings
    ) {
        ServiceResult<ProfileDocument> loaded = readAndValidateProfile(rawFileName);
        if (!loaded.success()) {
            return ServiceResult.error(loaded.message());
        }
        ProfileDocument doc = loaded.value();
        ProfileImportPreview preview = buildPreview(friendService.listAll(), doc);
        List<FriendRecord> merged = preview.buildMergedResult(
                policy == null ? MergeConflictPolicy.KEEP_EXISTING : policy,
                System.currentTimeMillis()
        );

        ServiceResult<List<FriendRecord>> saved = friendService.replaceAll(merged, true);
        if (!saved.success()) {
            return ServiceResult.error(saved.message());
        }
        if (applyGlobalSettings && doc.includesGlobalSettings() && doc.globalSettings() != null) {
            ServiceResult<GlobalSettings> settingsResult = settingsService.replaceAll(doc.globalSettings());
            if (!settingsResult.success()) {
                return ServiceResult.error("Friends merged, but failed to apply global settings: " + settingsResult.message());
            }
        }
        return ServiceResult.ok(preview,
                "Merged profile '" + doc.profileName() + "': +" + preview.toAdd().size()
                        + " added, " + preview.conflicts().size() + " conflicts (" + policy + "), "
                        + preview.keptSeparate().size() + " kept separate");
    }

    public ServiceResult<ProfileDocument> importReplace(
            String rawFileName,
            boolean explicitConfirmation,
            boolean applyGlobalSettings
    ) {
        if (!explicitConfirmation) {
            return ServiceResult.error("Replace is destructive and requires explicit confirmation");
        }
        ServiceResult<ProfileDocument> loaded = readAndValidateProfile(rawFileName);
        if (!loaded.success()) {
            return ServiceResult.error(loaded.message());
        }
        ProfileDocument doc = loaded.value();
        ServiceResult<List<FriendRecord>> saved = friendService.replaceAll(doc.friends(), true);
        if (!saved.success()) {
            return ServiceResult.error(saved.message());
        }
        if (applyGlobalSettings && doc.includesGlobalSettings() && doc.globalSettings() != null) {
            ServiceResult<GlobalSettings> settingsResult = settingsService.replaceAll(doc.globalSettings());
            if (!settingsResult.success()) {
                return ServiceResult.error("Friends replaced, but failed to apply global settings: " + settingsResult.message());
            }
        }
        return ServiceResult.ok(doc,
                "Replaced friend list with profile '" + doc.profileName() + "' (" + doc.friends().size() + " friends; pre-import backup saved)");
    }

    public static ProfileImportPreview buildPreview(List<FriendRecord> existingFriends, ProfileDocument profile) {
        List<String> warnings = new ArrayList<>();
        if (profile.includesUuids()) {
            warnings.add("Profile contains player UUIDs.");
        } else {
            warnings.add("Profile omits UUIDs; imported friends remain unresolved until encountered online.");
        }
        if (profile.includesServerBindings()) {
            warnings.add("Profile includes server addresses/bindings.");
        }
        if (profile.includesGlobalSettings()) {
            warnings.add("Profile includes optional global preferences.");
        }

        List<FriendRecord> toAdd = new ArrayList<>();
        List<FriendRecord> unchanged = new ArrayList<>();
        List<ProfileMergeConflict> conflicts = new ArrayList<>();
        List<FriendRecord> keptSeparate = new ArrayList<>();

        for (FriendRecord incoming : profile.friends()) {
            MatchOutcome match = findExistingMatch(existingFriends, incoming);
            switch (match.kind) {
                case NONE -> toAdd.add(incoming);
                case KEEP_SEPARATE -> keptSeparate.add(incoming);
                case MATCHED -> {
                    List<String> diffs = computeDifferences(match.existing, incoming);
                    if (diffs.isEmpty()) {
                        unchanged.add(incoming);
                    } else {
                        conflicts.add(new ProfileMergeConflict(match.existing, incoming, match.basis, diffs));
                    }
                }
            }
        }

        if (!keptSeparate.isEmpty()) {
            warnings.add(keptSeparate.size() + " incoming entries matched a verified username without matching UUID and were kept separate.");
        }

        return new ProfileImportPreview(profile, existingFriends, warnings, toAdd, unchanged, conflicts, keptSeparate);
    }

    private ServiceResult<ProfileDocument> readAndValidateProfile(String rawFileName) {
        String fileName;
        Path source;
        try {
            fileName = FriendValidator.normalizeProfileFileName(rawFileName);
            source = resolveSafeChild(importsDir, fileName);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }

        if (!Files.isRegularFile(source)) {
            return ServiceResult.error("Profile file not found in imports directory: " + fileName);
        }

        try {
            long size = Files.size(source);
            if (size > ProfileCodec.MAX_PROFILE_BYTES) {
                return ServiceResult.error("Profile file exceeds maximum size (" + ProfileCodec.MAX_PROFILE_BYTES + " bytes)");
            }
            String raw = Files.readString(source, StandardCharsets.UTF_8);
            ProfileDocument doc = ProfileCodec.decode(raw);
            return ServiceResult.ok(doc, "Valid profile");
        } catch (Exception ex) {
            return ServiceResult.error("Invalid profile '" + fileName + "': " + ex.getMessage());
        }
    }

    private static List<String> listProfileFiles(Path dir) {
        if (!Files.isDirectory(dir)) {
            return List.of();
        }
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.toLowerCase().endsWith(".fhprofile"))
                    .sorted(Comparator.naturalOrder())
                    .toList();
        } catch (IOException ex) {
            return List.of();
        }
    }

    private static Path resolveSafeChild(Path baseDir, String fileName) {
        Path resolved = baseDir.resolve(fileName).normalize();
        if (!resolved.startsWith(baseDir) || !resolved.getParent().equals(baseDir)) {
            throw new IllegalArgumentException("Path traversal rejected for: " + fileName);
        }
        return resolved;
    }

    private static MatchOutcome findExistingMatch(List<FriendRecord> existingFriends, FriendRecord incoming) {
        UUID incomingUuid = incoming.identity().uuid();
        if (incomingUuid != null) {
            for (FriendRecord existing : existingFriends) {
                if (incomingUuid.equals(existing.identity().uuid())) {
                    if (existing.identity().kind() == IdentityKind.OFFLINE_UUID
                            || incoming.identity().kind() == IdentityKind.OFFLINE_UUID) {
                        if (!Objects.equals(existing.identity().boundServerKey(), incoming.identity().boundServerKey())) {
                            continue;
                        }
                    }
                    return new MatchOutcome(MatchOutcome.Kind.MATCHED, existing, "UUID");
                }
            }
        }

        String incomingLower = incoming.identity().lowerPrimaryUsername();
        for (FriendRecord existing : existingFriends) {
            if (!existing.identity().lowerPrimaryUsername().equals(incomingLower)) {
                continue;
            }
            if (existing.identity().kind() == IdentityKind.AUTHENTICATED_UUID
                    || incoming.identity().kind() == IdentityKind.AUTHENTICATED_UUID) {
                // Different or missing UUID on an authenticated record: keep separate rather than silently merging
                return new MatchOutcome(MatchOutcome.Kind.KEEP_SEPARATE, existing, "Username conflict with authenticated UUID");
            }
            if (existing.identity().kind() == IdentityKind.USERNAME_FALLBACK
                    && incoming.identity().kind() == IdentityKind.USERNAME_FALLBACK) {
                if (Objects.equals(existing.identity().boundServerKey(), incoming.identity().boundServerKey())) {
                    return new MatchOutcome(MatchOutcome.Kind.MATCHED, existing, "Server-scoped username fallback");
                }
                continue;
            }
            if (existing.identity().kind() == IdentityKind.UNRESOLVED
                    && incoming.identity().kind() == IdentityKind.UNRESOLVED) {
                if (existing.scope().type() == FriendScopeType.GLOBAL && incoming.scope().type() == FriendScopeType.GLOBAL) {
                    return new MatchOutcome(MatchOutcome.Kind.MATCHED, existing, "Unresolved username");
                }
                if (existing.scope().equals(incoming.scope())) {
                    return new MatchOutcome(MatchOutcome.Kind.MATCHED, existing, "Unresolved scoped username");
                }
            }
        }
        return new MatchOutcome(MatchOutcome.Kind.NONE, null, null);
    }

    private static List<String> computeDifferences(FriendRecord existing, FriendRecord incoming) {
        List<String> diffs = new ArrayList<>();
        if (!existing.displayName().equals(incoming.displayName())) {
            diffs.add("displayName: '" + existing.displayName() + "' vs '" + incoming.displayName() + "'");
        }
        if (existing.settings().protectionEnabled() != incoming.settings().protectionEnabled()) {
            diffs.add("protectionEnabled: " + existing.settings().protectionEnabled() + " vs " + incoming.settings().protectionEnabled());
        }
        if (existing.settings().glowEnabled() != incoming.settings().glowEnabled()) {
            diffs.add("glowEnabled: " + existing.settings().glowEnabled() + " vs " + incoming.settings().glowEnabled());
        }
        if (existing.settings().nameTagEnabled() != incoming.settings().nameTagEnabled()) {
            diffs.add("nameTagEnabled: " + existing.settings().nameTagEnabled() + " vs " + incoming.settings().nameTagEnabled());
        }
        if (!existing.settings().nameTagColor().equals(incoming.settings().nameTagColor())) {
            diffs.add("nameTagColor: " + existing.settings().nameTagColor() + " vs " + incoming.settings().nameTagColor());
        }
        if (!existing.scope().equals(incoming.scope())) {
            diffs.add("scope: " + existing.scope().type() + " vs " + incoming.scope().type());
        }
        return diffs;
    }

    private record MatchOutcome(Kind kind, FriendRecord existing, String basis) {
        enum Kind {
            NONE,
            MATCHED,
            KEEP_SEPARATE
        }
    }
}

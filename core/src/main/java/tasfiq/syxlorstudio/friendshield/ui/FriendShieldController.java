package tasfiq.syxlorstudio.friendshield.ui;

import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScopeType;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.UiMode;
import tasfiq.syxlorstudio.friendshield.profile.MergeConflictPolicy;
import tasfiq.syxlorstudio.friendshield.profile.ProfileDocument;
import tasfiq.syxlorstudio.friendshield.profile.ProfileImportPreview;
import tasfiq.syxlorstudio.friendshield.service.FriendService;
import tasfiq.syxlorstudio.friendshield.service.ProfileService;
import tasfiq.syxlorstudio.friendshield.service.ServiceResult;
import tasfiq.syxlorstudio.friendshield.service.SettingsService;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * Shared, Minecraft-independent GUI state & action controller used by every version adapter.
 */
public final class FriendShieldController {
    public enum Tab {
        FRIENDS,
        PROTECTION,
        PROFILES,
        SETTINGS,
        FRIEND_SETTINGS
    }

    public enum ImportMode {
        MERGE,
        REPLACE
    }

    public static final long TOAST_DURATION_MS = 5500L;

    private final SettingsService settingsService;
    private final FriendService friendService;
    private final ProfileService profileService;

    private Tab activeTab;

    // Tab-scoped toast state
    private String toastMessage = "";
    private boolean toastIsError = false;
    private boolean toastShowUndo = false;
    private long toastExpiresAtMs = 0L;

    // Friends tab state
    private String quickAddInput = "";
    private FriendScopeType quickAddScope = FriendScopeType.GLOBAL;
    private String searchQuery = "";
    private FriendScopeType scopeFilter = null;
    private int friendsPage = 0;

    // Friend Settings state
    private UUID selectedFriendId = null;
    private String editDisplayName = "";
    private String editColorHex = "#38BDF8";
    private String editServerBindingInput = "";

    // Profiles tab state
    private String exportProfileName = "My Friends";
    private String exportFileName = "my_friends";
    private boolean exportIncludeUuids = true;
    private boolean exportIncludeBindings = false;
    private boolean exportIncludeGlobalSettings = false;
    private Path lastExportedPath = null;
    private String selectedImportFile = null;
    private ImportMode importMode = ImportMode.MERGE;
    private MergeConflictPolicy mergePolicy = MergeConflictPolicy.KEEP_EXISTING;
    private ProfileImportPreview activePreview = null;
    private boolean confirmReplaceArmed = false;

    // Settings tab state
    private String aliasLabelInput = "";
    private String aliasAddr1Input = "";
    private String aliasAddr2Input = "";
    private String accentHexInput;

    public FriendShieldController(
            SettingsService settingsService,
            FriendService friendService,
            ProfileService profileService
    ) {
        this.settingsService = settingsService;
        this.friendService = friendService;
        this.profileService = profileService;
        GlobalSettings snap = settingsService.snapshot();
        this.activeTab = parseInitialTab(snap.lastSelectedTab());
        this.accentHexInput = snap.accentColor();
    }

    private static Tab parseInitialTab(String tabName) {
        if ("CONTROLS".equalsIgnoreCase(tabName) || "GENERAL".equalsIgnoreCase(tabName)) {
            return Tab.SETTINGS;
        }
        try {
            Tab parsed = Tab.valueOf(tabName);
            return parsed == Tab.FRIEND_SETTINGS ? Tab.FRIENDS : parsed;
        } catch (Exception ignored) {
            return Tab.FRIENDS;
        }
    }

    public UiTheme theme() {
        return new UiTheme(settingsService.snapshot().accentColor());
    }

    public UiMode uiMode() {
        return settingsService.snapshot().uiMode();
    }

    public Tab activeTab() {
        return activeTab;
    }

    public void switchTab(Tab next) {
        this.activeTab = next;
        clearToast();
        this.confirmReplaceArmed = false;
        if (next != Tab.FRIEND_SETTINGS) {
            settingsService.setLastSelectedTab(next.name());
        }
    }

    public void showToast(String message, boolean isError, boolean allowUndo) {
        this.toastMessage = message == null ? "" : message;
        this.toastIsError = isError;
        this.toastShowUndo = allowUndo;
        this.toastExpiresAtMs = System.currentTimeMillis() + TOAST_DURATION_MS;
    }

    public void clearToast() {
        this.toastMessage = "";
        this.toastIsError = false;
        this.toastShowUndo = false;
        this.toastExpiresAtMs = 0L;
    }

    public boolean checkAndExpireToast() {
        if (toastMessage.isEmpty()) {
            return false;
        }
        if (System.currentTimeMillis() > toastExpiresAtMs) {
            boolean hadUndo = toastShowUndo;
            clearToast();
            return hadUndo;
        }
        return false;
    }

    public boolean isToastActive() {
        return !toastMessage.isEmpty() && System.currentTimeMillis() <= toastExpiresAtMs;
    }

    public String toastMessage() {
        return toastMessage;
    }

    public boolean toastIsError() {
        return toastIsError;
    }

    public boolean toastShowUndo() {
        return toastShowUndo;
    }

    // --- Friends state ---
    public String quickAddInput() { return quickAddInput; }
    public void setQuickAddInput(String value) { this.quickAddInput = value == null ? "" : value; }
    public FriendScopeType quickAddScope() { return quickAddScope; }
    public void toggleQuickAddScope() {
        this.quickAddScope = (quickAddScope == FriendScopeType.GLOBAL) ? FriendScopeType.SERVER_ONLY : FriendScopeType.GLOBAL;
    }
    public String searchQuery() { return searchQuery; }
    public void setSearchQuery(String value) {
        this.searchQuery = value == null ? "" : value;
        this.friendsPage = 0;
    }
    public FriendScopeType scopeFilter() { return scopeFilter; }
    public void cycleScopeFilter() {
        if (scopeFilter == null) scopeFilter = FriendScopeType.GLOBAL;
        else if (scopeFilter == FriendScopeType.GLOBAL) scopeFilter = FriendScopeType.SERVER_ONLY;
        else scopeFilter = null;
        this.friendsPage = 0;
    }
    public int friendsPage() { return friendsPage; }
    public void setFriendsPage(int page) { this.friendsPage = Math.max(0, page); }

    public void quickAdd(ObservedPlayer onlinePlayer) {
        ServerContext ctx = friendService.currentServerContext();
        ServiceResult<FriendRecord> res = friendService.addFriendByIgnOrUuid(quickAddInput, onlinePlayer, quickAddScope, ctx);
        showToast(res.message(), !res.success(), false);
        if (res.success()) {
            this.quickAddInput = "";
        }
    }

    public void removeFriendImmediate(UUID recordId) {
        ServiceResult<FriendRecord> res = friendService.removeFriend(recordId);
        if (activeTab == Tab.FRIEND_SETTINGS) {
            switchTab(Tab.FRIENDS);
        }
        showToast(res.message(), !res.success(), res.success());
    }

    public void undoRemove() {
        ServiceResult<FriendRecord> res = friendService.undoLastRemoval();
        showToast(res.message(), !res.success(), false);
    }

    public void openFriendSettings(FriendRecord friend) {
        this.selectedFriendId = friend.recordId();
        this.editDisplayName = friend.displayName();
        this.editColorHex = friend.settings().nameTagColor();
        this.editServerBindingInput = "";
        switchTab(Tab.FRIEND_SETTINGS);
    }

    // --- Friend Settings getters/setters ---
    public UUID selectedFriendId() { return selectedFriendId; }
    public String editDisplayName() { return editDisplayName; }
    public void setEditDisplayName(String value) { this.editDisplayName = value == null ? "" : value; }
    public String editColorHex() { return editColorHex; }
    public void setEditColorHex(String value) { this.editColorHex = value == null ? "" : value; }
    public String editServerBindingInput() { return editServerBindingInput; }
    public void setEditServerBindingInput(String value) { this.editServerBindingInput = value == null ? "" : value; }

    // --- Profiles getters/setters ---
    public String exportProfileName() { return exportProfileName; }
    public void setExportProfileName(String value) { this.exportProfileName = value == null ? "" : value; }
    public String exportFileName() { return exportFileName; }
    public void setExportFileName(String value) { this.exportFileName = value == null ? "" : value; }
    public boolean exportIncludeUuids() { return exportIncludeUuids; }
    public void toggleExportIncludeUuids() { this.exportIncludeUuids = !exportIncludeUuids; }
    public boolean exportIncludeBindings() { return exportIncludeBindings; }
    public void toggleExportIncludeBindings() { this.exportIncludeBindings = !exportIncludeBindings; }
    public boolean exportIncludeGlobalSettings() { return exportIncludeGlobalSettings; }
    public void toggleExportIncludeGlobalSettings() { this.exportIncludeGlobalSettings = !exportIncludeGlobalSettings; }
    public Path lastExportedPath() { return lastExportedPath; }
    public String selectedImportFile() { return selectedImportFile; }
    public ImportMode importMode() { return importMode; }
    public void setImportMode(ImportMode mode) {
        this.importMode = mode;
        this.confirmReplaceArmed = false;
    }
    public MergeConflictPolicy mergePolicy() { return mergePolicy; }
    public void toggleMergePolicy() {
        this.mergePolicy = (mergePolicy == MergeConflictPolicy.KEEP_EXISTING)
                ? MergeConflictPolicy.PREFER_INCOMING
                : MergeConflictPolicy.KEEP_EXISTING;
    }
    public ProfileImportPreview activePreview() { return activePreview; }
    public boolean confirmReplaceArmed() { return confirmReplaceArmed; }

    public void syncProfileFiles() {
        if (lastExportedPath == null || !Files.isRegularFile(lastExportedPath)) {
            List<String> exported = profileService.listExportedFiles();
            lastExportedPath = exported.isEmpty() ? null : profileService.exportsDir().resolve(exported.get(0));
        }
        List<String> importFiles = profileService.listImportableFiles();
        if (selectedImportFile != null && !importFiles.contains(selectedImportFile)) {
            selectedImportFile = null;
            activePreview = null;
        }
        if (selectedImportFile == null && !importFiles.isEmpty()) {
            selectedImportFile = importFiles.get(0);
        }
    }

    public void cycleImportFile() {
        List<String> importFiles = profileService.listImportableFiles();
        if (!importFiles.isEmpty()) {
            int idx = importFiles.indexOf(selectedImportFile);
            selectedImportFile = importFiles.get((idx + 1) % importFiles.size());
            activePreview = null;
            confirmReplaceArmed = false;
        }
    }

    public void exportProfile() {
        ServiceResult<Path> res = profileService.exportAll(
                exportProfileName, exportFileName, exportIncludeUuids, exportIncludeBindings, exportIncludeGlobalSettings
        );
        if (res.success() && res.value() != null) {
            this.lastExportedPath = res.value();
        }
        showToast(res.message(), !res.success(), false);
    }

    public String readLastExportJsonForClipboard() {
        if (lastExportedPath == null || !Files.isRegularFile(lastExportedPath)) {
            showToast("No exported .fhprofile available", true, false);
            return null;
        }
        try {
            String json = Files.readString(lastExportedPath, StandardCharsets.UTF_8);
            showToast("Copied JSON from " + lastExportedPath.getFileName(), false, false);
            return json;
        } catch (IOException ex) {
            showToast("Failed to copy JSON: " + ex.getMessage(), true, false);
            return null;
        }
    }

    public void stageClipboardJson(String clipboard) {
        ServiceResult<String> staged = profileService.stageValidatedClipboardImport(clipboard);
        if (staged.success()) {
            this.selectedImportFile = staged.value();
            ServiceResult<ProfileImportPreview> previewRes = profileService.previewImport(staged.value());
            this.activePreview = previewRes.success() ? previewRes.value() : null;
        }
        showToast(staged.message(), !staged.success(), false);
    }

    public void previewSelectedImport() {
        if (selectedImportFile == null) {
            return;
        }
        ServiceResult<ProfileImportPreview> res = profileService.previewImport(selectedImportFile);
        this.activePreview = res.success() ? res.value() : null;
        this.confirmReplaceArmed = false;
        showToast(res.message(), !res.success(), false);
    }

    public void applySelectedImport() {
        if (selectedImportFile == null) {
            return;
        }
        if (importMode == ImportMode.MERGE) {
            ServiceResult<ProfileImportPreview> res = profileService.importMerge(selectedImportFile, mergePolicy, false);
            this.activePreview = null;
            showToast(res.message(), !res.success(), false);
        } else if (!confirmReplaceArmed) {
            confirmReplaceArmed = true;
            showToast("Click 'Confirm Replace' to overwrite friend list (backup saved)", false, false);
        } else {
            confirmReplaceArmed = false;
            ServiceResult<ProfileDocument> res = profileService.importReplace(selectedImportFile, true, false);
            this.activePreview = null;
            showToast(res.message(), !res.success(), false);
        }
    }

    // --- Settings getters/setters ---
    public String aliasLabelInput() { return aliasLabelInput; }
    public void setAliasLabelInput(String value) { this.aliasLabelInput = value == null ? "" : value; }
    public String aliasAddr1Input() { return aliasAddr1Input; }
    public void setAliasAddr1Input(String value) { this.aliasAddr1Input = value == null ? "" : value; }
    public String aliasAddr2Input() { return aliasAddr2Input; }
    public void setAliasAddr2Input(String value) { this.aliasAddr2Input = value == null ? "" : value; }
    public String accentHexInput() { return accentHexInput; }
    public void setAccentHexInput(String value) { this.accentHexInput = value == null ? "" : value; }

    public void setUiMode(UiMode mode) {
        ServiceResult<GlobalSettings> res = settingsService.setUiMode(mode);
        showToast(res.message(), !res.success(), false);
    }

    public void applyAccentColor(String rawHex) {
        ServiceResult<GlobalSettings> res = settingsService.setAccentColor(rawHex);
        if (res.success()) {
            this.accentHexInput = res.value().accentColor();
        }
        showToast(res.message(), !res.success(), false);
    }

    public void addNetworkAlias() {
        ServiceResult<GlobalSettings> res = settingsService.addServerAlias(aliasLabelInput, aliasAddr1Input, aliasAddr2Input);
        if (res.success()) {
            aliasLabelInput = "";
            aliasAddr1Input = "";
            aliasAddr2Input = "";
        }
        showToast(res.message(), !res.success(), false);
    }
}

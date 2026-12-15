package tasfiq.syxlorstudio.friendshield.model;

import tasfiq.syxlorstudio.friendshield.FriendShieldConstants;
import tasfiq.syxlorstudio.friendshield.ui.UiTheme;

import java.util.List;
import java.util.Objects;

/**
 * Global FriendShield preferences kept separate from friend records.
 */
public final class GlobalSettings {
    private final int schemaVersion;
    private final boolean masterEnabled;
    private final boolean attackProtectionEnabled;
    private final boolean projectileProtectionEnabled;
    private final boolean projectileTrajectoryCheckEnabled;
    private final boolean blockedAttackNotificationEnabled;
    private final boolean blockedAttackActionbar;
    private final boolean diagnosticNotificationsEnabled;
    private final UiMode uiMode;
    private final String accentColor;
    private final String lastSelectedTab;
    private final List<ServerBindingProfile> networkProfiles;

    public GlobalSettings(
            int schemaVersion,
            boolean masterEnabled,
            boolean attackProtectionEnabled,
            boolean projectileProtectionEnabled,
            boolean projectileTrajectoryCheckEnabled,
            boolean blockedAttackNotificationEnabled,
            boolean blockedAttackActionbar,
            boolean diagnosticNotificationsEnabled,
            UiMode uiMode,
            String accentColor,
            String lastSelectedTab,
            List<ServerBindingProfile> networkProfiles
    ) {
        this.schemaVersion = schemaVersion;
        this.masterEnabled = masterEnabled;
        this.attackProtectionEnabled = attackProtectionEnabled;
        this.projectileProtectionEnabled = projectileProtectionEnabled;
        this.projectileTrajectoryCheckEnabled = projectileTrajectoryCheckEnabled;
        this.blockedAttackNotificationEnabled = blockedAttackNotificationEnabled;
        this.blockedAttackActionbar = blockedAttackActionbar;
        this.diagnosticNotificationsEnabled = diagnosticNotificationsEnabled;
        this.uiMode = uiMode == null ? UiMode.CUSTOM : uiMode;
        this.accentColor = (accentColor == null || accentColor.isBlank()) ? UiTheme.DEFAULT_ACCENT_HEX : accentColor;
        this.lastSelectedTab = (lastSelectedTab == null || lastSelectedTab.isBlank()) ? "FRIENDS" : lastSelectedTab;
        this.networkProfiles = networkProfiles == null ? List.of() : List.copyOf(networkProfiles);
    }

    public static GlobalSettings defaults() {
        return new GlobalSettings(
                FriendShieldConstants.SETTINGS_SCHEMA_VERSION,
                true,
                true,
                true,
                true,
                true,
                true,
                false,
                UiMode.CUSTOM,
                UiTheme.DEFAULT_ACCENT_HEX,
                "FRIENDS",
                List.of()
        );
    }

    public int schemaVersion() {
        return schemaVersion;
    }

    public boolean masterEnabled() {
        return masterEnabled;
    }

    public boolean attackProtectionEnabled() {
        return attackProtectionEnabled;
    }

    public boolean projectileProtectionEnabled() {
        return projectileProtectionEnabled;
    }

    public boolean projectileTrajectoryCheckEnabled() {
        return projectileTrajectoryCheckEnabled;
    }

    public boolean blockedAttackNotificationEnabled() {
        return blockedAttackNotificationEnabled;
    }

    public boolean blockedAttackActionbar() {
        return blockedAttackActionbar;
    }

    public boolean diagnosticNotificationsEnabled() {
        return diagnosticNotificationsEnabled;
    }

    public UiMode uiMode() {
        return uiMode;
    }

    public String accentColor() {
        return accentColor;
    }

    public String lastSelectedTab() {
        return lastSelectedTab;
    }

    public List<ServerBindingProfile> networkProfiles() {
        return networkProfiles;
    }

    public GlobalSettings withMasterEnabled(boolean value) {
        return new GlobalSettings(schemaVersion, value, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withAttackProtectionEnabled(boolean value) {
        return new GlobalSettings(schemaVersion, masterEnabled, value, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withProjectileProtectionEnabled(boolean value) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, value,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withProjectileTrajectoryCheckEnabled(boolean value) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                value, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withBlockedAttackNotificationEnabled(boolean value) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, value, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withBlockedAttackActionbar(boolean value) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, value,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withDiagnosticNotificationsEnabled(boolean value) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                value, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withUiMode(UiMode mode) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, mode, accentColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withAccentColor(String hexColor) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, hexColor, lastSelectedTab, networkProfiles);
    }

    public GlobalSettings withLastSelectedTab(String tab) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, tab, networkProfiles);
    }

    public GlobalSettings withNetworkProfiles(List<ServerBindingProfile> profiles) {
        return new GlobalSettings(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, profiles);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof GlobalSettings that)) return false;
        return schemaVersion == that.schemaVersion
                && masterEnabled == that.masterEnabled
                && attackProtectionEnabled == that.attackProtectionEnabled
                && projectileProtectionEnabled == that.projectileProtectionEnabled
                && projectileTrajectoryCheckEnabled == that.projectileTrajectoryCheckEnabled
                && blockedAttackNotificationEnabled == that.blockedAttackNotificationEnabled
                && blockedAttackActionbar == that.blockedAttackActionbar
                && diagnosticNotificationsEnabled == that.diagnosticNotificationsEnabled
                && uiMode == that.uiMode
                && accentColor.equals(that.accentColor)
                && lastSelectedTab.equals(that.lastSelectedTab)
                && networkProfiles.equals(that.networkProfiles);
    }

    @Override
    public int hashCode() {
        return Objects.hash(schemaVersion, masterEnabled, attackProtectionEnabled, projectileProtectionEnabled,
                projectileTrajectoryCheckEnabled, blockedAttackNotificationEnabled, blockedAttackActionbar,
                diagnosticNotificationsEnabled, uiMode, accentColor, lastSelectedTab, networkProfiles);
    }
}

package tasfiq.syxlorstudio.friendshield.service;

import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.model.ServerBindingProfile;
import tasfiq.syxlorstudio.friendshield.model.UiMode;
import tasfiq.syxlorstudio.friendshield.storage.JsonSettingsRepository;
import tasfiq.syxlorstudio.friendshield.storage.LoadResult;
import tasfiq.syxlorstudio.friendshield.validation.FriendValidator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/**
 * Single source of truth for global FriendShield settings and server-binding network profiles.
 */
public final class SettingsService {
    private static final Logger LOGGER = LoggerFactory.getLogger("FriendShield/Settings");

    private final JsonSettingsRepository repository;
    private final List<Consumer<GlobalSettings>> listeners = new CopyOnWriteArrayList<>();
    private final Object lock = new Object();
    private volatile GlobalSettings currentSettings;
    private volatile String lastLoadDiagnostic;

    public SettingsService(JsonSettingsRepository repository) {
        this.repository = repository;
        this.currentSettings = GlobalSettings.defaults();
    }

    public LoadResult<GlobalSettings> load() {
        synchronized (lock) {
            LoadResult<GlobalSettings> result = repository.load();
            this.currentSettings = result.value();
            this.lastLoadDiagnostic = result.diagnosticMessage();
            notifyListeners(this.currentSettings);
            return result;
        }
    }

    public GlobalSettings snapshot() {
        return currentSettings;
    }

    public String lastLoadDiagnostic() {
        return lastLoadDiagnostic;
    }

    public void addListener(Consumer<GlobalSettings> listener) {
        listeners.add(listener);
    }

    public ServiceResult<GlobalSettings> setMasterEnabled(boolean enabled) {
        return update(current -> current.withMasterEnabled(enabled),
                enabled ? "FriendShield enabled" : "FriendShield disabled (GUI and commands remain active)");
    }

    public ServiceResult<GlobalSettings> toggleMasterEnabled() {
        return setMasterEnabled(!currentSettings.masterEnabled());
    }

    public ServiceResult<GlobalSettings> setAttackProtectionEnabled(boolean enabled) {
        return update(current -> current.withAttackProtectionEnabled(enabled),
                "Attack protection " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<GlobalSettings> toggleAttackProtectionEnabled() {
        return setAttackProtectionEnabled(!currentSettings.attackProtectionEnabled());
    }

    public ServiceResult<GlobalSettings> setProjectileProtectionEnabled(boolean enabled) {
        return update(current -> current.withProjectileProtectionEnabled(enabled),
                "Projectile launch protection " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<GlobalSettings> toggleProjectileProtectionEnabled() {
        return setProjectileProtectionEnabled(!currentSettings.projectileProtectionEnabled());
    }

    public ServiceResult<GlobalSettings> setProjectileTrajectoryCheckEnabled(boolean enabled) {
        return update(current -> current.withProjectileTrajectoryCheckEnabled(enabled),
                "Projectile trajectory check " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<GlobalSettings> toggleProjectileTrajectoryCheckEnabled() {
        return setProjectileTrajectoryCheckEnabled(!currentSettings.projectileTrajectoryCheckEnabled());
    }

    public ServiceResult<GlobalSettings> setBlockedAttackNotificationEnabled(boolean enabled) {
        return update(current -> current.withBlockedAttackNotificationEnabled(enabled),
                "Blocked attack notifications " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<GlobalSettings> toggleBlockedAttackNotificationEnabled() {
        return setBlockedAttackNotificationEnabled(!currentSettings.blockedAttackNotificationEnabled());
    }

    public ServiceResult<GlobalSettings> setBlockedAttackActionbar(boolean actionbar) {
        return update(current -> current.withBlockedAttackActionbar(actionbar),
                "Blocked attack actionbar " + (actionbar ? "enabled" : "disabled (using chat)"));
    }

    public ServiceResult<GlobalSettings> toggleBlockedAttackActionbar() {
        return setBlockedAttackActionbar(!currentSettings.blockedAttackActionbar());
    }

    public ServiceResult<GlobalSettings> setDiagnosticNotificationsEnabled(boolean enabled) {
        return update(current -> current.withDiagnosticNotificationsEnabled(enabled),
                "Diagnostic notifications " + (enabled ? "enabled" : "disabled"));
    }

    public ServiceResult<GlobalSettings> setUiMode(UiMode mode) {
        if (mode == null) {
            return ServiceResult.error("UI mode cannot be null");
        }
        return update(current -> current.withUiMode(mode),
                "UI Mode set to " + (mode == UiMode.CUSTOM ? "Custom" : "Vanilla"));
    }

    public ServiceResult<GlobalSettings> toggleUiMode() {
        UiMode next = currentSettings.uiMode() == UiMode.CUSTOM ? UiMode.VANILLA : UiMode.CUSTOM;
        return setUiMode(next);
    }

    public ServiceResult<GlobalSettings> setAccentColor(String rawHex) {
        String normalized;
        try {
            normalized = FriendValidator.normalizeHexColor(rawHex);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }
        return update(current -> current.withAccentColor(normalized),
                "Accent color set to " + normalized);
    }

    public ServiceResult<GlobalSettings> setLastSelectedTab(String tab) {
        if (tab == null || tab.isBlank()) {
            return ServiceResult.error("Tab identifier cannot be blank");
        }
        return update(current -> current.withLastSelectedTab(tab.trim().toUpperCase(Locale.ROOT)), "Updated tab");
    }

    public ServiceResult<GlobalSettings> replaceAll(GlobalSettings nextSettings) {
        return update(ignored -> nextSettings, "Updated global settings");
    }

    public ServiceResult<GlobalSettings> addServerAlias(String profileLabel, String rawAddressA, String rawAddressB) {
        String label;
        String addrA;
        String addrB;
        try {
            label = FriendValidator.validateDisplayName(profileLabel);
            addrA = FriendValidator.normalizeServerKey(rawAddressA);
            addrB = FriendValidator.normalizeServerKey(rawAddressB);
        } catch (IllegalArgumentException ex) {
            return ServiceResult.error(ex.getMessage());
        }

        synchronized (lock) {
            List<ServerBindingProfile> next = new ArrayList<>(currentSettings.networkProfiles());
            Set<String> addresses = new LinkedHashSet<>();
            addresses.add(addrA);
            addresses.add(addrB);
            next.add(new ServerBindingProfile(UUID.randomUUID().toString(), label, addresses));
            return update(current -> current.withNetworkProfiles(next),
                    "Created network alias '" + label + "' linking " + addrA + " and " + addrB);
        }
    }

    public ServiceResult<GlobalSettings> removeNetworkProfile(String profileId) {
        synchronized (lock) {
            List<ServerBindingProfile> next = currentSettings.networkProfiles().stream()
                    .filter(p -> !p.id().equals(profileId))
                    .toList();
            if (next.size() == currentSettings.networkProfiles().size()) {
                return ServiceResult.error("Network profile not found");
            }
            return update(current -> current.withNetworkProfiles(next), "Removed network profile");
        }
    }

    public Set<String> expandServerAliases(String normalizedServerKey) {
        if (normalizedServerKey == null || normalizedServerKey.isEmpty()) {
            return Set.of();
        }
        Set<String> result = new LinkedHashSet<>();
        result.add(normalizedServerKey);
        for (ServerBindingProfile profile : currentSettings.networkProfiles()) {
            if (profile.addresses().contains(normalizedServerKey)) {
                result.addAll(profile.addresses());
            }
        }
        return Set.copyOf(result);
    }

    private ServiceResult<GlobalSettings> update(java.util.function.UnaryOperator<GlobalSettings> mutator, String message) {
        synchronized (lock) {
            GlobalSettings previous = currentSettings;
            GlobalSettings updated = mutator.apply(previous);
            if (updated.equals(previous)) {
                return ServiceResult.ok(updated, message);
            }
            try {
                repository.save(updated);
                this.currentSettings = updated;
                notifyListeners(updated);
                return ServiceResult.ok(updated, message);
            } catch (IOException ex) {
                LOGGER.error("Failed to save global settings: {}", ex.getMessage());
                return ServiceResult.error("Failed to persist settings: " + ex.getMessage());
            }
        }
    }

    private void notifyListeners(GlobalSettings settings) {
        for (Consumer<GlobalSettings> listener : listeners) {
            try {
                listener.accept(settings);
            } catch (RuntimeException ex) {
                LOGGER.warn("Settings listener failed: {}", ex.getMessage());
            }
        }
    }
}

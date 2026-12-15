package tasfiq.syxlorstudio.friendshield.core;

import tasfiq.syxlorstudio.friendshield.model.FriendIdentity;
import tasfiq.syxlorstudio.friendshield.model.FriendRecord;
import tasfiq.syxlorstudio.friendshield.model.FriendScope;
import tasfiq.syxlorstudio.friendshield.model.FriendSettings;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class IdentityAndProtectionTest {

    @Test
    void blocksProtectedGlobalAuthenticatedFriendAndRespectsAllSwitches() {
        UUID friendUuid = UUID.randomUUID();
        FriendRecord friend = FriendRecord.createNew(
                "Ally",
                FriendIdentity.authenticated(friendUuid, "Ally", List.of()),
                FriendScope.global(),
                FriendSettings.defaults(),
                1000L
        );
        FriendIndex index = FriendIndex.of(List.of(friend));
        ServerContext server = ServerContext.remote("remote:play.test.net:25565", "Test", true, Set.of());
        ObservedPlayer target = new ObservedPlayer(friendUuid, "Ally", true);

        GlobalSettings enabled = GlobalSettings.defaults();
        assertTrue(ProtectionEngine.evaluateMelee(enabled, index, server, target, true, false).isBlocked());
        assertTrue(ProtectionEngine.evaluateProjectile(enabled, index, server, target, true, false).isBlocked());

        // Master disabled -> ALLOW
        GlobalSettings masterOff = enabled.withMasterEnabled(false);
        ProtectionDecision masterDecision = ProtectionEngine.evaluateMelee(masterOff, index, server, target, true, false);
        assertFalse(masterDecision.isBlocked());
        assertEquals(ProtectionDecision.Reason.MASTER_DISABLED, masterDecision.reason());

        // Attack protection disabled -> ALLOW melee, BLOCK projectile
        GlobalSettings meleeOff = enabled.withAttackProtectionEnabled(false);
        assertEquals(ProtectionDecision.Reason.ATTACK_PROTECTION_DISABLED,
                ProtectionEngine.evaluateMelee(meleeOff, index, server, target, true, false).reason());
        assertTrue(ProtectionEngine.evaluateProjectile(meleeOff, index, server, target, true, false).isBlocked());

        // Projectile protection disabled -> ALLOW projectile, BLOCK melee
        GlobalSettings projOff = enabled.withProjectileProtectionEnabled(false);
        assertEquals(ProtectionDecision.Reason.PROJECTILE_PROTECTION_DISABLED,
                ProtectionEngine.evaluateProjectile(projOff, index, server, target, true, false).reason());
        assertTrue(ProtectionEngine.evaluateMelee(projOff, index, server, target, true, false).isBlocked());

        // Per-friend protection disabled -> ALLOW
        FriendIndex unprotectedIndex = FriendIndex.of(List.of(
                friend.withSettings(friend.settings().withProtectionEnabled(false), 2000L)
        ));
        assertEquals(ProtectionDecision.Reason.FRIEND_PROTECTION_DISABLED,
                ProtectionEngine.evaluateMelee(enabled, unprotectedIndex, server, target, true, false).reason());
    }

    @Test
    void allowsNonPlayersSelfAndEnemies() {
        UUID friendUuid = UUID.randomUUID();
        FriendRecord friend = FriendRecord.createNew(
                "Ally",
                FriendIdentity.authenticated(friendUuid, "Ally", List.of()),
                FriendScope.global(),
                FriendSettings.defaults(),
                1000L
        );
        FriendIndex index = FriendIndex.of(List.of(friend));
        ServerContext server = ServerContext.remote("remote:play.test.net:25565", "Test", true, Set.of());
        GlobalSettings settings = GlobalSettings.defaults();

        assertEquals(ProtectionDecision.Reason.NOT_A_PLAYER,
                ProtectionEngine.evaluateMelee(settings, index, server, new ObservedPlayer(friendUuid, "Ally", true), false, false).reason());
        assertEquals(ProtectionDecision.Reason.SELF_TARGET,
                ProtectionEngine.evaluateMelee(settings, index, server, new ObservedPlayer(friendUuid, "Ally", true), true, true).reason());
        assertEquals(ProtectionDecision.Reason.NOT_A_FRIEND,
                ProtectionEngine.evaluateMelee(settings, index, server, new ObservedPlayer(UUID.randomUUID(), "Enemy", true), true, false).reason());
    }

    @Test
    void failsOpenForUnresolvedAmbiguousAndSpoofedUsernames() {
        UUID realFriendUuid = UUID.randomUUID();
        FriendRecord authFriend = FriendRecord.createNew(
                "RealAlly",
                FriendIdentity.authenticated(realFriendUuid, "RealAlly", List.of()),
                FriendScope.global(),
                FriendSettings.defaults(),
                1000L
        );
        FriendRecord unresolvedFriend = FriendRecord.createNew(
                "PendingPal",
                FriendIdentity.unresolved("PendingPal", List.of()),
                FriendScope.global(),
                FriendSettings.defaults(),
                1000L
        );
        FriendIndex index = FriendIndex.of(List.of(authFriend, unresolvedFriend));
        ServerContext server = ServerContext.remote("remote:cracked.net:25565", "Cracked", false, Set.of());
        GlobalSettings settings = GlobalSettings.defaults();

        // Spoofed player with RealAlly's username on an offline server -> MUST NOT block!
        UUID spoofedUuid = UUID.nameUUIDFromBytes("OfflinePlayer:RealAlly".getBytes(StandardCharsets.UTF_8));
        ProtectionDecision spoofDecision = ProtectionEngine.evaluateMelee(
                settings, index, server, new ObservedPlayer(spoofedUuid, "RealAlly", false), true, false
        );
        assertFalse(spoofDecision.isBlocked());
        assertEquals(ProtectionDecision.Reason.IDENTITY_UNRESOLVED, spoofDecision.reason());

        // Unresolved friend -> MUST NOT block!
        ProtectionDecision unresolvedDecision = ProtectionEngine.evaluateMelee(
                settings, index, server, new ObservedPlayer(UUID.randomUUID(), "PendingPal", true), true, false
        );
        assertFalse(unresolvedDecision.isBlocked());
        assertEquals(ProtectionDecision.Reason.IDENTITY_UNRESOLVED, unresolvedDecision.reason());
    }

    @Test
    void enforcesServerScopeAndNetworkAliasesAndOfflineUuids() {
        UUID offlineUuid = UUID.nameUUIDFromBytes("OfflinePlayer:LanBuddy".getBytes(StandardCharsets.UTF_8));
        assertTrue(ObservedPlayer.isDeterministicOfflineUuid(offlineUuid, "LanBuddy"));

        FriendRecord offlineFriend = FriendRecord.createNew(
                "LanBuddy",
                FriendIdentity.offline(offlineUuid, "LanBuddy", "remote:mc.alpha.net:25565", List.of()),
                FriendScope.serverOnly(Set.of("remote:mc.alpha.net:25565")),
                FriendSettings.defaults(),
                1000L
        );
        FriendIndex index = FriendIndex.of(List.of(offlineFriend));
        GlobalSettings settings = GlobalSettings.defaults();

        ServerContext alpha = ServerContext.remote("remote:mc.alpha.net:25565", "Alpha", false, Set.of());
        ServerContext alphaProxyAlias = ServerContext.remote(
                "remote:eu.alpha.net:25565", "EU Alpha", false, Set.of("remote:mc.alpha.net:25565", "remote:eu.alpha.net:25565"));
        ServerContext beta = ServerContext.remote("remote:mc.beta.net:25565", "Beta", false, Set.of());

        ObservedPlayer observed = new ObservedPlayer(offlineUuid, "LanBuddy", false);
        assertTrue(ProtectionEngine.evaluateMelee(settings, index, alpha, observed, true, false).isBlocked());
        assertTrue(ProtectionEngine.evaluateMelee(settings, index, alphaProxyAlias, observed, true, false).isBlocked());

        ProtectionDecision wrongServer = ProtectionEngine.evaluateMelee(settings, index, beta, observed, true, false);
        assertFalse(wrongServer.isBlocked());
        assertEquals(ProtectionDecision.Reason.SCOPE_MISMATCH, wrongServer.reason());
    }
}

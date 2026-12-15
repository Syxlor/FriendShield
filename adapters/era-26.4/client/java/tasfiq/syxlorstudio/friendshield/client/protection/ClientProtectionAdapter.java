package tasfiq.syxlorstudio.friendshield.client.protection;

import tasfiq.syxlorstudio.friendshield.client.server.ClientServerContextResolver;
import tasfiq.syxlorstudio.friendshield.core.FriendIndex;
import tasfiq.syxlorstudio.friendshield.core.ObservedPlayer;
import tasfiq.syxlorstudio.friendshield.core.ProtectionDecision;
import tasfiq.syxlorstudio.friendshield.core.ProtectionEngine;
import tasfiq.syxlorstudio.friendshield.core.ServerContext;
import tasfiq.syxlorstudio.friendshield.model.GlobalSettings;
import tasfiq.syxlorstudio.friendshield.service.FriendService;
import tasfiq.syxlorstudio.friendshield.service.SettingsService;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SnowballItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.WindChargeItem;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Minecraft 1.21.11 client adapter for melee and supported outgoing projectile protection.
 */
public final class ClientProtectionAdapter {
    private static final int TRAJECTORY_STEPS = 16;

    private final SettingsService settingsService;
    private final FriendService friendService;
    private final ClientNotificationManager notifications;

    public ClientProtectionAdapter(
            SettingsService settingsService,
            FriendService friendService,
            ClientNotificationManager notifications
    ) {
        this.settingsService = settingsService;
        this.friendService = friendService;
        this.notifications = notifications;
    }

    public void registerFabricCallbacks() {
        // Public Fabric API melee attack hook invoked right before MultiPlayerGameMode.attack sends ServerboundInteractPacket.
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            if (!world.isClientSide()) {
                return InteractionResult.PASS;
            }
            if (shouldBlockMelee(player, entity)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });

        // Public Fabric API item-use hook invoked right before MultiPlayerGameMode.useItem sends ServerboundUseItemPacket.
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!world.isClientSide()) {
                return InteractionResult.PASS;
            }
            if (shouldBlockImmediateProjectileUse(player, hand)) {
                return InteractionResult.FAIL;
            }
            return InteractionResult.PASS;
        });
    }

    public boolean shouldBlockMelee(Player attacker, Entity target) {
        GlobalSettings settings = settingsService.snapshot();
        if (!settings.masterEnabled() || !settings.attackProtectionEnabled()) {
            return false;
        }
        if (!(target instanceof Player targetPlayer)) {
            return false;
        }
        boolean isSelf = attacker != null && targetPlayer.getUUID().equals(attacker.getUUID());
        ServerContext ctx = friendService.currentServerContext();
        FriendIndex index = friendService.getIndexSnapshot();
        ObservedPlayer observed = ClientServerContextResolver.fromPlayer(targetPlayer, ctx.onlineModeLikely());

        ProtectionDecision decision = ProtectionEngine.evaluateMelee(settings, index, ctx, observed, true, isSelf);
        if (decision.isBlocked()) {
            notifications.notifyBlocked(decision, "melee attack");
            return true;
        }
        if (decision.diagnosticMessage() != null) {
            notifications.notifyDiagnostic(decision);
        }
        return false;
    }

    /**
     * Checks 1.21.11 piercing-weapon stab attacks (e.g., spears) along the weapon's reach before STAB packet dispatch.
     */
    public boolean shouldBlockPiercingAttack(Player attacker) {
        GlobalSettings settings = settingsService.snapshot();
        if (!settings.masterEnabled() || !settings.attackProtectionEnabled() || attacker == null) {
            return false;
        }
        ItemStack stack = attacker.getMainHandItem();
        AttackRange range = stack.getOrDefault(DataComponents.ATTACK_RANGE, AttackRange.defaultFor(attacker));
        float maxReach = attacker.isCreative() ? range.maxCreativeReach() : range.maxReach();

        Player targetedFriend = findDirectTargetedPlayer(attacker, maxReach, range.hitboxMargin());
        if (targetedFriend == null) {
            return false;
        }
        return shouldBlockMelee(attacker, targetedFriend);
    }

    /**
     * Checks supported immediate-launch projectiles fired via MultiPlayerGameMode.useItem.
     */
    public boolean shouldBlockImmediateProjectileUse(Player player, InteractionHand hand) {
        GlobalSettings settings = settingsService.snapshot();
        if (!settings.masterEnabled() || !settings.projectileProtectionEnabled() || player == null) {
            return false;
        }
        ItemStack stack = player.getItemInHand(hand);
        if (stack.isEmpty()) {
            return false;
        }
        Item item = stack.getItem();
        boolean supportedImmediate = (item instanceof SnowballItem)
                || (item instanceof EggItem)
                || (item instanceof WindChargeItem)
                || (item instanceof CrossbowItem && CrossbowItem.isCharged(stack));
        if (!supportedImmediate) {
            return false;
        }

        double speed = (item instanceof CrossbowItem) ? 3.15 : 1.5;
        double gravity = (item instanceof WindChargeItem) ? 0.0 : 0.03;
        return checkLaunchPathForProtectedFriend(player, speed, gravity, "projectile");
    }

    /**
     * Checks supported charge-release projectiles launched via MultiPlayerGameMode.releaseUsingItem (Bow, Trident).
     */
    public boolean shouldBlockReleaseProjectile(Player player) {
        GlobalSettings settings = settingsService.snapshot();
        if (!settings.masterEnabled() || !settings.projectileProtectionEnabled() || player == null) {
            return false;
        }
        ItemStack active = player.getUseItem();
        if (active.isEmpty()) {
            return false;
        }
        Item item = active.getItem();
        if (item instanceof BowItem) {
            float power = BowItem.getPowerForTime(player.getTicksUsingItem());
            if (power < 0.1f) {
                return false;
            }
            return checkLaunchPathForProtectedFriend(player, power * 3.0, 0.05, "bow shot");
        }
        if (item instanceof TridentItem) {
            if (player.getTicksUsingItem() < 10) {
                return false;
            }
            return checkLaunchPathForProtectedFriend(player, 2.5, 0.05, "trident throw");
        }
        return false;
    }

    private boolean checkLaunchPathForProtectedFriend(Player shooter, double initialSpeed, double gravity, String label) {
        GlobalSettings settings = settingsService.snapshot();
        ServerContext ctx = friendService.currentServerContext();
        FriendIndex index = friendService.getIndexSnapshot();

        // Fast direct crosshair player check first
        Player directTarget = findDirectTargetedPlayer(shooter, 24.0, 0.25f);
        if (directTarget != null && evaluateProjectileTarget(settings, index, ctx, shooter, directTarget, label)) {
            return true;
        }

        if (!settings.projectileTrajectoryCheckEnabled()) {
            return false;
        }

        // Bounded ballistic step check along initial velocity (launch-time only, never per-tick)
        Level level = shooter.level();
        Vec3 pos = shooter.getEyePosition(1.0f);
        Vec3 vel = shooter.getLookAngle().normalize().scale(initialSpeed);

        for (int step = 0; step < TRAJECTORY_STEPS; step++) {
            Vec3 nextPos = pos.add(vel);
            if (level.clip(new ClipContext(pos, nextPos, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter)).getType()
                    != HitResult.Type.MISS) {
                break;
            }

            AABB stepBox = new AABB(pos, nextPos).inflate(0.35);
            EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                    level,
                    shooter,
                    pos,
                    nextPos,
                    stepBox,
                    e -> e instanceof Player && e.isPickable() && !e.getUUID().equals(shooter.getUUID()),
                    0.2f
            );
            if (hit != null && hit.getEntity() instanceof Player hitPlayer) {
                if (evaluateProjectileTarget(settings, index, ctx, shooter, hitPlayer, label)) {
                    return true;
                }
                break;
            }

            pos = nextPos;
            vel = vel.scale(0.99).subtract(0.0, gravity, 0.0);
        }
        return false;
    }

    private boolean evaluateProjectileTarget(
            GlobalSettings settings,
            FriendIndex index,
            ServerContext ctx,
            Player shooter,
            Player target,
            String label
    ) {
        boolean isSelf = target.getUUID().equals(shooter.getUUID());
        ObservedPlayer observed = ClientServerContextResolver.fromPlayer(target, ctx.onlineModeLikely());
        ProtectionDecision decision = ProtectionEngine.evaluateProjectile(settings, index, ctx, observed, true, isSelf);
        if (decision.isBlocked()) {
            notifications.notifyBlocked(decision, label);
            return true;
        }
        if (decision.diagnosticMessage() != null) {
            notifications.notifyDiagnostic(decision);
        }
        return false;
    }

    private static Player findDirectTargetedPlayer(Player attacker, double range, float margin) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.crosshairPickEntity instanceof Player picked && range >= 3.0) {
            return picked;
        }
        Vec3 eye = attacker.getEyePosition(1.0f);
        Vec3 look = attacker.getLookAngle();
        Vec3 end = eye.add(look.scale(range));
        AABB box = attacker.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0 + margin);
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(
                attacker.level(),
                attacker,
                eye,
                end,
                box,
                e -> e instanceof Player && e.isPickable() && !e.getUUID().equals(attacker.getUUID()),
                margin
        );
        if (hit != null && hit.getEntity() instanceof Player hitPlayer) {
            return hitPlayer;
        }
        return null;
    }
}

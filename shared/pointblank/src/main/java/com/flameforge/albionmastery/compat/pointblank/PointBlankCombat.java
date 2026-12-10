package com.flameforge.albionmastery.compat.pointblank;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.HitContext;
import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import com.vicmatskiv.pointblank.util.HitScan;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

import javax.annotation.Nullable;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Supplier;

/**
 * Point Blank 的命中归属和战斗加成。
 *
 * <p>它打人用的是 {@code playerAttack(player)}，和原版挥砍分不开，伤害源里也没有枪。所以包住
 * {@code HurtingItem.hurtEntity}：进出之间记一条「玩家 + 枪 + 目标」，里面那次 {@code hurt} 的伤害源对象
 * 也记下来，裁决只认这个对象。慢速投射物（火箭、榴弹）进 {@code hurtEntity} 时手上传的是弹药，
 * 它们的爆炸又是原版爆炸伤害源，所以开火时就给投射物记上枪，直击和爆炸都按这个认。
 *
 * <p>加伤和命中经验在它调 {@code hurt} 的那一刻做（相当于 TACZ 的命中前事件），两个平台都走这里，
 * 不经平台的受伤事件。经验按加成前的伤害、而且只在这一下真的打进去了才发。
 */
public final class PointBlankCombat {

    private static final ThreadLocal<Deque<Shot>> SHOTS = ThreadLocal.withInitial(ArrayDeque::new);

    private PointBlankCombat() {
    }

    private static final class Shot {
        final ServerPlayer player;
        final Entity target;
        @Nullable
        final ResolvedWeapon weapon;
        @Nullable
        final ItemStack gunStack;
        @Nullable
        final Entity projectile;
        final EntityHitResult hit;
        @Nullable
        DamageSource source;

        Shot(ServerPlayer player, Entity target, @Nullable ResolvedWeapon weapon, @Nullable ItemStack gunStack,
             @Nullable Entity projectile, EntityHitResult hit) {
            this.player = player;
            this.target = target;
            this.weapon = weapon;
            this.gunStack = gunStack;
            this.projectile = projectile;
            this.hit = hit;
        }
    }

    /** 包住 {@code hurtEntity} 整个调用。服务端的玩家开枪才记。 */
    public static float wrapHurtEntity(LivingEntity shooter, EntityHitResult hit, @Nullable Entity projectile,
                                       @Nullable ItemStack gunStack, Supplier<Float> body) {
        if (!(shooter instanceof ServerPlayer player) || hit == null || hit.getEntity() == null) {
            return body.get();
        }
        ResolvedWeapon weapon = gunStack != null && gunStack.getItem() instanceof GunItem gun
                ? PointBlankSupport.of(gun) : PointBlankSupport.fromProjectile(projectile);
        ItemStack held = gunStack != null && gunStack.getItem() instanceof GunItem ? gunStack : null;
        SHOTS.get().push(new Shot(player, hit.getEntity(), weapon, held, projectile, hit));
        try {
            return body.get();
        } finally {
            SHOTS.get().pop();
        }
    }

    /** {@code hurtEntity} 里那一次 {@code target.hurt(source, amount)}。 */
    public static boolean wrapShotHurt(Entity target, DamageSource source, float amount, HurtCall call) {
        Shot shot = SHOTS.get().peek();
        if (shot == null || target != shot.target) {
            return call.hurt(target, source, amount);
        }
        shot.source = source;
        if (shot.weapon == null || amount <= 0.0F || !(target instanceof LivingEntity victim)
                || victim == shot.player || !victim.isAlive() || shot.player.isSpectator()) {
            return call.hurt(target, source, amount);
        }
        ServerPlayer player = shot.player;
        if (!DamageVerdict.handledBy(WeaponKeys.PROVIDER_POINTBLANK_GUN, source, victim, player)) {
            return call.hurt(target, source, amount);
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return call.hurt(target, source, amount);
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        ResolvedWeapon weapon = shot.weapon;
        LivingEntity scaled = Platform.get().partParent(victim) instanceof LivingEntity parent ? parent : victim;
        // 它自己乘爆头倍率时也是这么判的，这里再算一遍只为喂给爆头 / 打身体的特化
        boolean headshot = HitScan.isHeadshot(victim, shot.hit.getLocation());

        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);
        // 霰弹每颗弹丸各进一次 hurtEntity；同一 tick 同一目标的连击层 ComboTracker 自己按一下算
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, scaled, headshot)
                * SpecializationEffects.critMultiplier(spec, player.getRandom())
                * ComboTracker.hit(player, scaled, spec);
        float dealt = Math.abs(multiplier - 1.0D) > 1.0E-6D ? (float) (amount * multiplier) : amount;

        boolean wasAlive = victim.isAlive();
        boolean landed = call.hurt(target, source, dealt);
        if (landed) {
            awardHitXp(player, data, weapon, scaled, amount, snapshot);
            if (wasAlive && !victim.isAlive()) {
                refillOnKill(player, weapon, shot.gunStack, victim);
            }
        }
        return landed;
    }

    /** 它的爆炸逐个实体调 {@code hurt}；只管记过枪的投射物炸出来的那些。 */
    public static boolean wrapExplosionHurt(Entity target, DamageSource source, float amount, HurtCall call) {
        if (amount <= 0.0F || !(target instanceof LivingEntity victim)
                || !(source.getEntity() instanceof ServerPlayer player) || victim == player || !victim.isAlive()
                || player.isSpectator()) {
            return call.hurt(target, source, amount);
        }
        ResolvedWeapon weapon = PointBlankSupport.fromProjectile(source.getDirectEntity());
        if (weapon == null || !DamageVerdict.handledBy(WeaponKeys.PROVIDER_POINTBLANK_GUN, source, victim, player)) {
            return call.hurt(target, source, amount);
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return call.hurt(target, source, amount);
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        LivingEntity scaled = Platform.get().partParent(victim) instanceof LivingEntity parent ? parent : victim;
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, scaled, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom());
        float dealt = Math.abs(multiplier - 1.0D) > 1.0E-6D ? (float) (amount * multiplier) : amount;

        boolean wasAlive = victim.isAlive();
        boolean landed = call.hurt(target, source, dealt);
        if (landed) {
            // 只有被火箭正面砸中的那个给命中经验，波及的不给（同 TACZ 爆炸弹）
            Shot shot = SHOTS.get().peek();
            if (shot != null && shot.target == target && shot.projectile == source.getDirectEntity()) {
                awardHitXp(player, data, weapon, scaled, amount, snapshot);
            }
            if (wasAlive && !victim.isAlive()) {
                refillOnKill(player, weapon, null, victim);
            }
        }
        return landed;
    }

    /**
     * 这一下归不归 Point Blank。只认两样正面证据：{@code hurtEntity} 里那次 {@code hurt} 的伤害源对象，
     * 和直接实体是开火时记过枪的投射物。主手拿着枪不算数。
     */
    @Nullable
    static Attribution attribute(HitContext hit) {
        ResolvedWeapon fromProjectile = PointBlankSupport.fromProjectile(hit.direct());
        if (fromProjectile != null) {
            return Attribution.of(WeaponKeys.PROVIDER_POINTBLANK_GUN, fromProjectile);
        }
        // 嵌套时取最内层：栈顶先问
        for (Shot shot : SHOTS.get()) {
            if (shot.source == hit.source() && shot.player == hit.attacker()
                    && (hit.victim() == null || hit.victim() == shot.target)) {
                return Attribution.of(WeaponKeys.PROVIDER_POINTBLANK_GUN, shot.weapon);
            }
        }
        return null;
    }

    static boolean handles(HitContext hit) {
        Attribution attribution = attribute(hit);
        return attribution != null && attribution.weapon() != null;
    }

    private static void awardHitXp(ServerPlayer player, MasteryData data, ResolvedWeapon weapon,
                                   LivingEntity living, float baseAmount, MasteryConfig.Snapshot snapshot) {
        if (baseAmount <= 0.0F || living == player || living instanceof ArmorStand) {
            return;
        }
        if (living instanceof Player && !MasteryConfig.COMMON.xpFromPlayerDamage.get()) {
            return;
        }
        double perDamage = MasteryConfig.COMMON.xpPerDamage.get();
        if (perDamage <= 0.0D) {
            return;
        }
        double raw = Math.min(baseAmount * perDamage, MasteryConfig.COMMON.maxXpPerHit.get());
        MasteryHelper.awardXp(data, weapon, Math.max(1L, Math.round(raw)), snapshot);
    }

    /** 击杀补弹：往打死它的那把枪的弹匣里补回一部分，不动背包。 */
    private static void refillOnKill(ServerPlayer player, ResolvedWeapon weapon, @Nullable ItemStack gunStack,
                                     LivingEntity killed) {
        ItemStack stack = gunStack;
        if (stack == null) {
            ResourceLocation id = weapon.weaponId();
            stack = id == null ? null : PointBlankSupport.heldGun(player, id);
        }
        if (stack == null || !(stack.getItem() instanceof GunItem gun)) {
            return;
        }
        SpecializationValues values = SpecializationEffects.forStack(player, stack);
        double ratio = values.killRefill();
        if (ratio <= 0.0D) {
            return;
        }
        if (!(killed instanceof Player)) {
            ratio *= MasteryConfig.COMMON.killRefillMobRatio.get();
        }
        if (ratio <= 0.0D) {
            return;
        }
        FireModeInstance mode = GunItem.getFireModeInstance(stack);
        if (mode == null) {
            return;
        }
        ItemStack gunStackFinal = stack;
        int capacity = PointBlankHandling.withHolder(player, () -> gun.getMaxAmmoCapacity(gunStackFinal, mode));
        if (capacity <= 0 || capacity == Integer.MAX_VALUE) {
            return;
        }
        int current = GunItem.getAmmo(stack, mode);
        if (current >= capacity) {
            return;
        }
        // 至少补 1 发：小弹匣按比例算出来不到半发，四舍五入成 0 就等于没有这个特化
        int refill = Math.max(1, (int) Math.round(capacity * ratio));
        GunItem.setAmmo(stack, mode, Math.min(capacity, current + refill));
    }

    @FunctionalInterface
    public interface HurtCall {
        boolean hurt(Entity target, DamageSource source, float amount);
    }
}

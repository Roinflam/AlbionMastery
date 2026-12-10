package com.flameforge.albionmastery.compat.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.Attribution;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;

/**
 * Superb Warfare 枪械的加伤、命中经验和击杀补弹。它没有「命中前改伤害」的事件，加伤放在加载器的受伤事件里
 * （Forge 的 LivingHurtEvent，HIGH），由平台模块的薄入口转进来。
 *
 * <p>一发子弹对一个目标会进两次受伤：先穿甲部分、再普通部分（{@code ProjectileEntity.performDamage}，两次之间清无敌时间）。
 * 两次乘同一个倍率，暴击只掷一次、连击只叠一层；命中经验两次各按加成前的伤害算，合起来受一次单次上限。
 */
public final class SuperbWarfareCombat {

    /** 弹匣剩多少以下算「最后几发」，和 TACZ 的一致。 */
    private static final double LAST_ROUND_SHARE = 0.3D;

    // 维度分组并行时各组线程各记各的，免得别的维度的一发把这里的第二段伤害当成新的一发
    private static final ThreadLocal<Shot> LAST_SHOT = new ThreadLocal<>();

    private SuperbWarfareCombat() {
    }

    private static final class Shot {
        final Entity direct;
        final LivingEntity victim;
        final int tick;
        final double multiplier;
        double xpGiven;

        Shot(Entity direct, LivingEntity victim, int tick, double multiplier) {
            this.direct = direct;
            this.victim = victim;
            this.tick = tick;
            this.multiplier = multiplier;
        }
    }

    public static float onHurt(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F || !(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return amount;
        }
        if (victim == player) {
            return amount;
        }
        Attribution attribution = DamageVerdict.attribution(source, victim, player);
        if (attribution == null || attribution.weapon() == null
                || !WeaponKeys.PROVIDER_SUPERBWARFARE_GUN.equals(attribution.providerId())) {
            return amount;
        }
        ResolvedWeapon weapon = attribution.weapon();
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return amount;
        }
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        boolean explosion = source.is(DamageTypeTags.IS_EXPLOSION);
        Entity direct = source.getDirectEntity();
        int tick = player.server.getTickCount();

        Shot shot = LAST_SHOT.get();
        boolean secondPart = shot != null && direct != null && shot.direct == direct && shot.victim == victim
                && shot.tick == tick;
        if (!secondPart) {
            double multiplier = multiplier(player, data, weapon, snapshot, victim, source, explosion);
            shot = direct == null ? null : new Shot(direct, victim, tick, multiplier);
            LAST_SHOT.set(shot);
            if (shot == null) {
                // 激光：一次射线命中只进一次受伤，不用记
                if (!explosion) {
                    awardHitXp(player, data, weapon, victim, amount, snapshot, null);
                }
                return apply(amount, multiplier);
            }
        }
        // 爆炸是溅射，和 TACZ 一样只加伤、不发命中经验
        if (!explosion) {
            awardHitXp(player, data, weapon, victim, amount, snapshot, shot);
        }
        return apply(amount, shot.multiplier);
    }

    private static float apply(float amount, double multiplier) {
        return Math.abs(multiplier - 1.0D) > 1.0E-6D ? (float) (amount * multiplier) : amount;
    }

    private static double multiplier(ServerPlayer player, MasteryData data, ResolvedWeapon weapon,
                                     MasteryConfig.Snapshot snapshot, LivingEntity victim, DamageSource source,
                                     boolean explosion) {
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, weapon, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, weapon, snapshot);
        // 爆头体现在它自己的伤害类型上（gunfire_headshot、laser_headshot 这几种）；爆炸不分部位
        Boolean headShot = explosion ? null : isHeadshot(source);
        double multiplier = bonus.multiplier() * spec.damage()
                * SpecializationEffects.conditionalMultiplier(spec, player, victim, headShot)
                * SpecializationEffects.critMultiplier(spec, player.getRandom());
        if (!explosion) {
            multiplier *= ComboTracker.hit(player, victim, spec);
            multiplier *= lastRoundMultiplier(player, weapon, spec);
        }
        return multiplier;
    }

    private static boolean isHeadshot(DamageSource source) {
        return source.typeHolder().unwrapKey()
                .map(key -> key.location().getPath().contains("headshot"))
                .orElse(false);
    }

    private static double lastRoundMultiplier(ServerPlayer player, ResolvedWeapon weapon, SpecializationValues spec) {
        if (spec.lastRoundDamage() == 1.0D) {
            return 1.0D;
        }
        ItemStack stack = SuperbWarfareSupport.heldGun(player, weapon.weaponId());
        if (stack == null) {
            return 1.0D;
        }
        GunData gun = GunData.from(stack);
        int capacity = SuperbWarfareSupport.magazineCapacity(gun, spec);
        if (capacity <= 0) {
            return 1.0D;
        }
        // 子弹飞到时这一发已经从弹匣里扣掉了，看的是打完这一发还剩多少
        return gun.ammo.get() <= Math.ceil(capacity * LAST_ROUND_SHARE) ? spec.lastRoundDamage() : 1.0D;
    }

    private static void awardHitXp(ServerPlayer player, MasteryData data, ResolvedWeapon weapon,
                                   LivingEntity living, float baseAmount, MasteryConfig.Snapshot snapshot,
                                   @Nullable Shot shot) {
        // 只有打到活体才给经验；盔甲架、无敌的、创造模式或关了 PVP 的玩家不给，免得对着打不死的东西刷
        if (!living.isAlive() || living instanceof ArmorStand || living.isInvulnerable()) {
            return;
        }
        if (living instanceof Player target && (target.getAbilities().invulnerable
                || !player.server.isPvpAllowed() || !MasteryConfig.COMMON.xpFromPlayerDamage.get())) {
            return;
        }
        double perDamage = MasteryConfig.COMMON.xpPerDamage.get();
        if (perDamage <= 0.0D) {
            return;
        }
        double cap = MasteryConfig.COMMON.maxXpPerHit.get();
        double given = shot == null ? 0.0D : shot.xpGiven;
        double raw = Math.min(baseAmount * perDamage, cap - given);
        if (raw <= 0.0D) {
            return;
        }
        if (shot != null) {
            shot.xpGiven += raw;
        }
        // 穿甲、普通两段各凑整会多出 1 点，第二段不足 1 的舍掉
        long amount = shot != null && given > 0.0D ? Math.round(raw) : Math.max(1L, Math.round(raw));
        if (amount > 0L) {
            MasteryHelper.awardXp(data, weapon, amount, snapshot);
        }
    }

    /**
     * 击杀补弹：用枪打死目标后往弹匣里补回一部分子弹。补的是弹匣里的数，不动背包弹药；
     * 直接从背包取弹的枪没有弹匣，跳过。
     */
    public static void onDeath(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator() || victim == player) {
            return;
        }
        Attribution attribution = DamageVerdict.attribution(source, victim, player);
        if (attribution == null || attribution.weapon() == null
                || !WeaponKeys.PROVIDER_SUPERBWARFARE_GUN.equals(attribution.providerId())) {
            return;
        }
        ItemStack stack = SuperbWarfareSupport.heldGun(player, attribution.weapon().weaponId());
        if (stack == null) {
            return;
        }
        SpecializationValues values = SpecializationEffects.forStack(player, stack);
        if (values.killRefill() <= 0.0D) {
            return;
        }
        GunData gun = GunData.from(stack);
        if (gun.useBackpackAmmo()) {
            return;
        }
        int capacity = SuperbWarfareSupport.magazineCapacity(gun, values);
        int current = gun.ammo.get();
        if (capacity <= 0 || current >= capacity) {
            return;
        }
        double ratio = values.killRefill();
        if (!(victim instanceof Player)) {
            ratio *= MasteryConfig.COMMON.killRefillMobRatio.get();
        }
        if (ratio <= 0.0D) {
            return;
        }
        // 至少补 1 发：小弹匣手枪按比例算出来不到半发，四舍五入成 0 会让这个特化在手枪上没感觉
        int refill = Math.max(1, (int) Math.round(capacity * ratio));
        gun.ammo.set(Math.min(capacity, current + refill));
        gun.save();
    }

    public static void clear() {
        LAST_SHOT.remove();
    }
}

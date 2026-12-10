package com.flameforge.albionmastery.compat.slashblade;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.DamageAttribution;
import com.flameforge.albionmastery.mastery.spec.SpecKnockback;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.platform.PlatformData;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import com.flameforge.albionmastery.weapon.compat.SlashBladeStates;
import com.flameforge.albionmastery.weapon.compat.SlashBladeSupport;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import mods.flammpfeil.slashblade.entity.EntityAbstractSummonedSword;
import mods.flammpfeil.slashblade.entity.EntityDrive;
import mods.flammpfeil.slashblade.entity.EntityJudgementCut;
import mods.flammpfeil.slashblade.slasharts.SlashArts;
import mods.flammpfeil.slashblade.util.NBTHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.UUID;

/**
 * 拔刀剑的战斗逻辑，只收原版类型。拔刀剑的事件两个平台不是一套类型，订阅在各平台的薄入口里。
 *
 * <p>伤害一律在命中时一处算全，不走挥砍事件：召唤剑、Drive、审判斩和连段里直接判定的几招都不发挥砍事件。
 * 召唤剑吃「幻影剑」；Drive、审判斩吃「刀身」和「SA」；挥砍和斩击特效吃「刀身」，拔刀技时间窗里再吃「SA」。
 */
public final class SlashBladeCombat {

    /** 拔刀剑把「这一下怎么击退」存在目标身上的键。 */
    private static final String KNOCKBACK_FACTOR = "knockback_factor";

    private static final String TAG_SLASH_ART = "albionmastery_slash_art";

    /** 拔刀技开始后多少 tick 内的斩击算作拔刀技的一部分。 */
    private static final int SLASH_ART_WINDOW_TICKS = 30;

    /** 玩家 -&gt; 最近一次放拔刀技的世界 tick。只在服务端主线程读写。 */
    private static final Map<UUID, Long> SLASH_ART_TICKS = new ConcurrentHashMap<>();

    private SlashBladeCombat() {
    }

    /**
     * @return 要写回的伤害；不归拔刀剑管时原样返回
     */
    public static float onBladeHurt(LivingEntity target, DamageSource source, float amount) {
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return amount;
        }
        if (amount <= 0.0F) {
            return amount;
        }
        if (target == player || !target.isAlive()) {
            return amount;
        }
        if (!DamageVerdict.handledBy(WeaponKeys.PROVIDER_SLASHBLADE, source, target, player)) {
            return amount;
        }
        Entity direct = source.getDirectEntity();
        boolean swing = DamageAttribution.isMeleeSwing(player, source);
        if (!swing && (direct == null || direct == player || !SlashBladeSupport.isBladeEntity(direct))) {
            return amount;
        }
        // 剑飞在半路玩家换成了枪，不能吃枪的特化
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        ResolvedWeapon blade = WeaponResolver.resolve(player.getMainHandItem(), snapshot.splitMeleeByPack);
        if (blade == null || !WeaponKeys.PROVIDER_SLASHBLADE.equals(blade.providerId())) {
            return amount;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return amount;
        }
        MasteryHelper.Bonus bonus = MasteryHelper.computeBonus(data, blade, snapshot);
        SpecializationValues spec = SpecializationEffects.forData(data, blade, snapshot);

        double part;
        if (direct instanceof EntityDrive || direct instanceof EntityJudgementCut) {
            // Drive 继承自召唤剑，但它是拔刀技打出去的剑气，不是幻影剑
            part = spec.directDamage() * spec.saDamage();
        } else if (direct instanceof EntityAbstractSummonedSword sword) {
            // 拔刀技放出来的剑（附属包的几种拔刀技就是放一圈召唤剑）算拔刀技，平时的幻影剑算幻影剑
            part = PlatformData.get().entityData(sword).getBoolean(TAG_SLASH_ART) ? spec.saDamage() : spec.summonedDamage();
        } else {
            part = spec.directDamage() * (isInSlashArt(player) ? spec.saDamage() : 1.0D);
        }
        double multiplier = bonus.multiplier() * spec.damage() * part
                * SpecializationEffects.conditionalMultiplier(spec, player, target, null)
                * SpecializationEffects.critMultiplier(spec, player.getRandom())
                * ComboTracker.hit(player, target, spec);
        float result = amount;
        if (Math.abs(multiplier - 1.0D) > 1.0E-6D) {
            result = (float) (amount * multiplier);
        }
        // 拔刀剑的击退不走原版那套：出手前先把「这一下怎么击退」写进目标身上，它自己的击退监听读这个值，
        // 多数招式写的是「不击退」并直接取消击退事件，挂在后面的监听根本收不到。
        // 所以有这个值就直接缩放它（不击退的招式缩放了还是不击退，这是拔刀剑连段的设计），没有才走通用那套
        CompoundTag persistent = SlashBladeStates.persistentData(target);
        if (persistent.contains(KNOCKBACK_FACTOR)) {
            if (spec.knockback() != 1.0D) {
                Vec3 factor = NBTHelper.getVector3d(persistent, KNOCKBACK_FACTOR);
                NBTHelper.putVector3d(persistent, KNOCKBACK_FACTOR, factor.scale(spec.knockback()));
            }
        } else {
            SpecKnockback.mark(target, player.getUUID(), spec.knockback());
        }
        return result;
    }

    /** 拔刀技时间窗里生成的召唤剑打上「拔刀技」标记。 */
    public static void onSummonedSwordSpawn(Entity entity, Level level, boolean loadedFromDisk) {
        if (level.isClientSide() || loadedFromDisk
                || !(entity instanceof EntityAbstractSummonedSword sword)
                || !(sword.getShooter() instanceof ServerPlayer player)) {
            return;
        }
        if (isInSlashArt(player)) {
            PlatformData.get().entityData(sword).putBoolean(TAG_SLASH_ART, true);
        }
    }

    /**
     * 记下玩家放了拔刀技。拔刀技由好几段斩击组成，事件本身分不出「普通连段还是拔刀技」，
     * 所以发动时打个时间戳，之后一小段时间里的斩击都按拔刀技算。
     */
    public static void recordSlashArt(boolean canceled, @Nullable LivingEntity entity,
                                      @Nullable SlashArts.ArtsType type, @Nullable ResourceLocation combo) {
        if (canceled || !(entity instanceof ServerPlayer player)) {
            return;
        }
        // 蓄力不够时拔刀剑也会发这个事件（类型是失败、没有招式）。不挡的话，短按一下右键，
        // 之后一秒半里的普通斩击都能吃到拔刀技倍率，可以无限刷
        if (type == SlashArts.ArtsType.Fail || combo == null || combo.equals(SlashBladeStates.noneCombo())) {
            return;
        }
        SLASH_ART_TICKS.put(player.getUUID(), player.level().getGameTime());
    }

    private static boolean isInSlashArt(ServerPlayer player) {
        Long start = SLASH_ART_TICKS.get(player.getUUID());
        if (start == null) {
            return false;
        }
        long elapsed = player.level().getGameTime() - start;
        if (elapsed < 0L || elapsed > SLASH_ART_WINDOW_TICKS) {
            SLASH_ART_TICKS.remove(player.getUUID(), start);
            return false;
        }
        return true;
    }

    /**
     * 按特化倍率缩放这次加到刀上的刀魂数，带小数时按概率取整，长期平均正好是倍率。
     *
     * @param player 击杀者；刀魂事件只带刀，由平台入口找出来
     * @return 要写回的刀魂数；不用改时原样返回
     */
    public static int scaleProudSoul(@Nullable ServerPlayer player, ItemStack blade, int count) {
        if (player == null || player.getMainHandItem() != blade || count <= 0) {
            return count;
        }
        ResolvedWeapon weapon = SlashBladeSupport.resolve(blade);
        if (weapon == null) {
            return count;
        }
        double factor = SpecializationEffects.forWeapon(player, weapon).soulGain();
        if (factor == 1.0D) {
            return count;
        }
        double scaled = count * factor;
        int whole = (int) Math.floor(scaled);
        if (player.getRandom().nextDouble() < scaled - whole) {
            whole++;
        }
        return Math.max(0, whole);
    }

    public static void onLoggedOut(Player player) {
        SLASH_ART_TICKS.remove(player.getUUID());
    }
}

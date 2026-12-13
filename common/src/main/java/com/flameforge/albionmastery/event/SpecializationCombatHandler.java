package com.flameforge.albionmastery.event;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.ComboTracker;
import com.flameforge.albionmastery.mastery.spec.FrenzyTracker;
import com.flameforge.albionmastery.mastery.spec.SpecKnockback;
import com.flameforge.albionmastery.mastery.spec.SpecMoveSpeed;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.mastery.spec.SpecializationManager;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.WeaponResolver;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import com.flameforge.albionmastery.mastery.spec.DamageAttribution;
import javax.annotation.Nullable;
import com.flameforge.albionmastery.mastery.spec.MeleeSwingTracker;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.MinecraftServer;


// 伤害倍率类的效果（暴击、连击、条件倍率）留在各来源自己的战斗处理器里，要在伤害结算之前改数；这里的都是结算之后才有意义
// 击杀补弹要碰 TACZ 的类，放在 GunCombatHandler 里随 TACZ 按需注册；这个类只用原版 / Forge 事件，可以无条件自动注册
public final class SpecializationCombatHandler {

    private SpecializationCombatHandler() {
    }

    // 用 LivingDamageEvent 不用 LivingHurtEvent：前者是护甲、抗性扣完后真正掉的血，吸血按它算才不会「打满甲目标只掉 1 血却回了 5 血」
    // 优先级放最低，让别的模组先改完伤害
    public static void onLivingDamage(LivingEntity victim, DamageSource source, float amount) {
        if (amount <= 0.0F) {
            return;
        }
        if (!(source.getEntity() instanceof ServerPlayer player) || player.isSpectator()) {
            return;
        }
        LivingEntity target = victim;
        if (target == player || !target.isAlive()) {
            return;
        }
        // 横扫余伤 / 溅射不触发命中特效：一刀扫五个怪不该点燃五次、吸五份血
        if (DamageAttribution.isSplashHit(player, source, target)) {
            return;
        }
        SpecializationValues values = valuesFor(player, source);
        if (values == null) {
            return;
        }
        applyOnHitEffects(player, target, values);
        if (values.lifeSteal() <= 0.0D) {
            return;
        }
        // 回血量按目标剩余血量封顶：一枪 200 伤害打在 20 血的怪身上，不该回 200 血的 10%
        float effective = Math.min(amount, target.getHealth());
        float heal = (float) (effective * values.lifeSteal());
        if (heal > 0.0F && player.getHealth() < player.getMaxHealth()) {
            specHeal(player, heal);
        }
    }

    // 霰弹的弹丸同一 tick 命中多次，不该各掷一次
    // 按「目标 + 攻击者」记：两个人同一 tick 打同一只怪，各掷各的
    private static final Map<LivingEntity, Roll> ROLLED = Collections.synchronizedMap(new WeakHashMap<>());

    private record Roll(long tick, java.util.UUID attacker) {
    }

    // 新生魔艺的结算窗口会放大窗口内的回血，吸血、击杀回血不该被它再放大一次
    private static final ThreadLocal<boolean[]> SPEC_HEALING = ThreadLocal.withInitial(() -> new boolean[1]);

    private static void specHeal(ServerPlayer player, float amount) {
        boolean[] healing = SPEC_HEALING.get();
        healing[0] = true;
        try {
            player.heal(amount);
        } finally {
            healing[0] = false;
        }
    }

    public static boolean isSpecHealing() {
        return SPEC_HEALING.get()[0];
    }

    private static final int IGNITE_SECONDS = 4;

    private static final int SLOW_TICKS = 60;

    private static final int WEAKEN_TICKS = 80;

    // 同一 tick 对同一个目标只掷一次：霰弹每颗弹丸各掷一次的话，「30% 点燃」就成了必定点燃
    private static void applyOnHitEffects(ServerPlayer player, LivingEntity target, SpecializationValues values) {
        if (values.igniteChance() <= 0.0D && values.slowChance() <= 0.0D && values.weakenChance() <= 0.0D) {
            return;
        }
        long now = player.level().getGameTime();
        Roll last = ROLLED.put(target, new Roll(now, player.getUUID()));
        if (last != null && last.tick() == now && last.attacker().equals(player.getUUID())) {
            return;
        }
        RandomSource random = player.getRandom();
        if (values.igniteChance() > 0.0D && random.nextDouble() < values.igniteChance()) {
            target.setSecondsOnFire(IGNITE_SECONDS);
        }
        if (values.slowChance() > 0.0D && random.nextDouble() < values.slowChance()) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLOW_TICKS, 1), player);
        }
        if (values.weakenChance() > 0.0D && random.nextDouble() < values.weakenChance()) {
            target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, WEAKEN_TICKS, 0), player);
        }
    }

    public static void onLivingDeath(LivingEntity victim, DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer player)
                || player.isSpectator() || victim == player) {
            return;
        }
        // 被横扫余伤带走的怪不算这一刀杀的：连杀回血和嗜战层数都按真正点中的那个目标算
        if (DamageAttribution.isSplashHit(player, source, victim)) {
            return;
        }
        SpecializationValues values = valuesFor(player, source);
        if (values == null) {
            return;
        }
        if (values.killHeal() > 0.0D && player.getHealth() < player.getMaxHealth()) {
            specHeal(player, (float) (player.getMaxHealth() * values.killHeal()));
        }
        FrenzyTracker.onKill(player, values);
    }

    // 这个事件在主手物品 NBT 有任何变化时都会触发（枪开一枪弹药数变了也算），节流在 SpecMoveSpeed.refresh 里（值没变就不动属性）
    public static void onEquipmentChange(LivingEntity entity, EquipmentSlot slot) {
        if (slot != EquipmentSlot.MAINHAND) {
            return;
        }
        if (entity instanceof ServerPlayer player) {
            SpecMoveSpeed.refresh(player);
        }
    }

    public static void onServerTickEnd(@Nullable MinecraftServer server) {
        if (server == null) {
            return;
        }
        long gameTime = server.overworld().getGameTime();
        ComboTracker.tick(gameTime);
        FrenzyTracker.tick(gameTime);
        SpecKnockback.clear();
        DamageAttribution.endArsDamage();
    }

    public static float onKnockBack(LivingEntity entity, float strength) {
        float result = strength;
        if (entity.level().isClientSide()) {
            return result;
        }
        double factor = SpecKnockback.factorFor(entity);
        if (factor != 1.0D) {
            result = (float) (strength * factor);
        }
        return result;
    }

    // 用 LivingHurtEvent（护甲结算之前），和攻击方的加成同一阶段，语义是「这一下打得没那么疼」而不是「无视护甲再减一截」
    // 优先级放低，让攻击方的加成先算完
    public static float onPlayerHurt(LivingEntity victim, DamageSource source, float amount) {
        float result = amount;
        if (amount <= 0.0F
                || !(victim instanceof ServerPlayer player) || player.isSpectator()) {
            return result;
        }
        SpecializationValues values = currentValues(player, player.getMainHandItem());
        if (values == null || values.damageTaken() == 1.0D) {
            return result;
        }
        result = (float) (amount * values.damageTaken());
        return result;
    }

    public static void onPlayerLoggedOut(Player entity) {
        if (entity instanceof ServerPlayer player) {
            ComboTracker.forget(player.getUUID());
            FrenzyTracker.forget(player.getUUID());
            SpecMoveSpeed.remove(player);
        }
    }

    // 别让静态表攥着实体引用
    public static void onServerStopping() {
        ComboTracker.clear();
        FrenzyTracker.clear();
        MeleeSwingTracker.clear();
        // 切换冷却也是静态表：单人退出到标题界面时进程还在，不清的话下一个存档接着吃上一个的冷却
        SpecializationManager.clearAll();
    }

    private static SpecializationValues currentValues(ServerPlayer player, ItemStack stack) {
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.enableSpecialization) {
            return null;
        }
        ResolvedWeapon weapon = WeaponResolver.resolve(stack, snapshot.splitMeleeByPack);
        // 防具拿在手上不算，穿着时的受伤倍率由 ArmorCombat 另算
        if (weapon == null || WeaponKeys.PROVIDER_ARMOR.equals(weapon.providerId())) {
            return null;
        }
        return valuesOf(player, weapon);
    }

    @Nullable
    private static SpecializationValues valuesFor(ServerPlayer player, net.minecraft.world.damagesource.DamageSource source) {
        SpecializationValues ars = DamageAttribution.arsValuesFor(player, source);
        if (ars != null) {
            return MasteryConfig.serverSnapshot().enableSpecialization ? ars : null;
        }
        ResolvedWeapon weapon = DamageAttribution.weaponFor(player, source);
        return weapon == null ? null : valuesOf(player, weapon);
    }

    private static SpecializationValues valuesOf(ServerPlayer player, ResolvedWeapon weapon) {
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        if (!snapshot.enableSpecialization) {
            return null;
        }
        MasteryData data = MasteryHelper.get(player);
        if (data == null) {
            return null;
        }
        return SpecializationEffects.forData(data, weapon, snapshot);
    }
}

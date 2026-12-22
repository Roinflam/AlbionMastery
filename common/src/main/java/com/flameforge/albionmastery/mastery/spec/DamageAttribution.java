package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.MeleeDamage;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

// 按伤害本身的来路认武器，不按攻击者当时的主手：主手拿枪放寒冰射线会被当枪打的，荆棘甲会吃主手武器的特化，三叉戟扔出去后主手是空的。
// 来路依次是：铁枪子弹（带着开火时的整份组装结果）、铁魔法的法术伤害源、新生魔艺结算期间由 ArsCombatHandler 登记的法术、箭和三叉戟（射出时记在实体上）、TACZ 子弹（带枪的 ID）、
// 玩家亲手挥出的一下（伤害类型须是原版「玩家攻击」且主手是近战武器）、拔刀剑的斩击特效（主手还得是拔刀剑）。
// 都不是（荆棘、爆炸、着火、魔法伤害类型的杂项）就不算任何武器，特化效果一概不触发
public final class DamageAttribution {

    private record ArsWindow(ServerPlayer caster, @Nullable ResolvedWeapon weapon, SpecializationValues values,
                             int tick) {
    }

    // 多线程结算的服务端上各组线程各结算各的；tick 末尾的兜底只清得到主线程，所以读的时候再核一次 tick
    private static final ThreadLocal<ArsWindow> ARS = new ThreadLocal<>();

    private DamageAttribution() {
    }

    @Nullable
    private static ArsWindow arsWindow(ServerPlayer player) {
        ArsWindow window = ARS.get();
        if (window == null || window.caster() != player) {
            return null;
        }
        if (player.server != null && player.server.getTickCount() != window.tick()) {
            return null;
        }
        return window;
    }

    public static void beginArsDamage(ServerPlayer caster, @Nullable ResolvedWeapon weapon,
                                      SpecializationValues values) {
        ARS.set(new ArsWindow(caster, weapon, values, caster.server == null ? 0 : caster.server.getTickCount()));
    }

    // 每 tick 末尾兜底清一次：别的模组取消了伤害事件时 Post 不会来
    public static void endArsDamage() {
        ARS.remove();
    }

    // 法术里各符文合并后的那一份，不是单个符文的
    @Nullable
    public static SpecializationValues arsValuesFor(ServerPlayer player, DamageSource source) {
        ArsWindow window = arsWindow(player);
        return window != null && isArsDamage(source) ? window.values() : null;
    }

    // 只看窗口的话，魔艺那边伤害被挡掉时不发结束事件，窗口会一直开到 tick 结束，
    // 同一 tick 里的箭、子弹、挥砍都会被错认成法术
    private static boolean isArsDamage(DamageSource source) {
        SourceAdapter ars = SourceRegistry.get(WeaponKeys.PROVIDER_ARS_NOUVEAU);
        return ars != null && ars.ownsDamageSource(source);
    }

    @Nullable
    public static ResolvedWeapon arsWindowWeapon(ServerPlayer player, DamageSource source) {
        ArsWindow window = arsWindow(player);
        return window != null && window.weapon() != null && isArsDamage(source) ? window.weapon() : null;
    }

    @Nullable
    public static ResolvedWeapon weaponFor(ServerPlayer player, DamageSource source) {
        return DamageVerdict.weapon(source, null, player);
    }

    // 带上受击方，同一次伤害里各战斗处理器共用一份裁决
    @Nullable
    public static ResolvedWeapon weaponFor(ServerPlayer player, DamageSource source, LivingEntity victim) {
        return DamageVerdict.weapon(source, victim, player);
    }

    // 铁魔法很多法术、新生魔艺的全部伤害、荆棘反伤的直接来源也是玩家本人，靠伤害类型和真正的近战分开
    public static boolean isMeleeSwing(ServerPlayer player, DamageSource source) {
        return MeleeDamage.isSwing(player, source);
    }

    // 原版横扫和不少模组的溅射、连锁，用的伤害源和亲手打的一下完全一样，只能靠这一 tick 玩家点的是谁来分（见 MeleeSwingTracker）；
    // 不分的话每个被扫到的目标都当一次完整挥砍：倍率再乘一遍、经验再发一份、吸血和命中特效各触发一次
    public static boolean isSplashHit(ServerPlayer player, DamageSource source, LivingEntity target) {
        // 有调用记录的（Point Blank 的子弹、简易刀剑的技能、法术）伤害源和挥砍一样，但不是挥砍，谈不上余伤
        // 长矛一次戳穿几个目标，每个都是实打实的一击，也不算余伤
        return isMeleeSwing(player, source) && !MeleeDamage.isModded(source)
                && !MeleeSwingTracker.isDirectTarget(player, target)
                && !DamageVerdict.of(source, target, player).claimed();
    }

}

package com.flameforge.albionmastery.mastery.spec;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.weapon.source.DamageVerdict;
import com.flameforge.albionmastery.weapon.source.SourceAdapter;
import com.flameforge.albionmastery.weapon.source.SourceRegistry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;

import javax.annotation.Nullable;

/**
 * 一次伤害算在哪件武器头上。吸血、命中特效、击杀回血、嗜战这些「命中后」的特化效果都靠它认武器。
 *
 * <p>以前一律按攻击者当时的主手算，漏洞很多：主手拿枪放寒冰射线，法术伤害会被当成枪打的再乘一遍枪的特化；
 * 穿着荆棘甲拿什么武器，荆棘反伤就吃什么武器的特化；三叉戟扔出去以后主手是空的，三叉戟的特化全都不触发。
 * 现在按伤害本身的来路认：
 * <ol>
 *     <li>铁枪子弹：子弹带着开火那一刻的整份组装结果，里面就是那把枪；改装件的爆炸、闪电、魂火也算这颗子弹的；</li>
 *     <li>铁魔法的法术伤害：伤害源里带着是哪个法术；</li>
 *     <li>新生魔艺的法术伤害：结算期间由 {@code ArsCombatHandler} 登记的那个法术（主效果符文）；</li>
 *     <li>箭和三叉戟：射出去时记在实体上的武器；</li>
 *     <li>TACZ 子弹：子弹自己带着枪的 ID，开枪后换了武器也不会认错；</li>
 *     <li>玩家亲手挥出去的一下：伤害类型必须是原版的「玩家攻击」，而且主手得是近战武器；</li>
 *     <li>拔刀剑的斩击特效、召唤剑、Drive、审判斩：主手还得是拔刀剑（剑飞在半路换成枪，不吃枪的特化）。</li>
 * </ol>
 * 都不是（荆棘、爆炸、着火、魔法伤害类型的杂项）就不算任何武器的，特化效果一概不触发。
 */
public final class DamageAttribution {

    /** 魔艺正在结算伤害的施法者，以及那个法术对应的武器。 */
    private record ArsWindow(ServerPlayer caster, @Nullable ResolvedWeapon weapon, SpecializationValues values,
                             int tick) {
    }

    // 维度分组并行时各组线程各结算各的；tick 末尾的兜底只清得到主线程，所以读的时候再核一次 tick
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

    /**
     * 魔艺法术伤害开始结算（{@code SpellDamageEvent.Pre}）。
     *
     * @param caster 施法者
     * @param weapon 法术主效果对应的武器，可为 null
     * @param values 法术里各符文合并后的特化数值
     */
    public static void beginArsDamage(ServerPlayer caster, @Nullable ResolvedWeapon weapon,
                                      SpecializationValues values) {
        ARS.set(new ArsWindow(caster, weapon, values, caster.server == null ? 0 : caster.server.getTickCount()));
    }

    /**
     * 魔艺法术伤害结算结束（{@code SpellDamageEvent.Post}），或者每 tick 末尾兜底清一次
     * ——别的模组取消了伤害事件时 Post 不会来。
     */
    public static void endArsDamage() {
        ARS.remove();
    }

    /**
     * 新生魔艺法术伤害的特化数值：法术里各符文合并后的那一份，不是单个符文的。
     *
     * @param player 攻击者
     * @param source 伤害源
     * @return 数值；这次不是魔艺法术伤害返回 null
     */
    @Nullable
    public static SpecializationValues arsValuesFor(ServerPlayer player, DamageSource source) {
        ArsWindow window = arsWindow(player);
        return window != null && isArsDamage(source) ? window.values() : null;
    }

    /**
     * 登记的魔艺结算窗口对不对得上这次伤害：同一个施法者，而且伤害源确实是魔艺的法术伤害。
     * 只看窗口的话，魔艺那边伤害被挡掉时不发结束事件，窗口会一直开到 tick 结束，
     * 同一 tick 里的箭、子弹、挥砍都会被错认成法术。
     */
    private static boolean isArsDamage(DamageSource source) {
        SourceAdapter ars = SourceRegistry.get(WeaponKeys.PROVIDER_ARS_NOUVEAU);
        return ars != null && ars.ownsDamageSource(source);
    }

    /**
     * 魔艺结算窗口里登记的那件武器，这次伤害对得上窗口时才给。
     *
     * @param player 攻击者
     * @param source 伤害源
     * @return 武器；不是这个窗口里的魔艺法术伤害返回 null
     */
    @Nullable
    public static ResolvedWeapon arsWindowWeapon(ServerPlayer player, DamageSource source) {
        ArsWindow window = arsWindow(player);
        return window != null && window.weapon() != null && isArsDamage(source) ? window.weapon() : null;
    }

    /**
     * 这一下伤害算哪件武器。各来源按 {@code SourceAdapter.attributeOrder()} 依次表态，见 {@link DamageVerdict}。
     *
     * @param player 攻击者
     * @param source 伤害源
     * @return 武器；不算任何武器时返回 null
     */
    @Nullable
    public static ResolvedWeapon weaponFor(ServerPlayer player, DamageSource source) {
        return DamageVerdict.weapon(source, null, player);
    }

    /**
     * 同 {@link #weaponFor(ServerPlayer, DamageSource)}，带上受击方，和同一次伤害里各战斗处理器共用一份裁决。
     */
    @Nullable
    public static ResolvedWeapon weaponFor(ServerPlayer player, DamageSource source, LivingEntity victim) {
        return DamageVerdict.weapon(source, victim, player);
    }

    /**
     * 是不是玩家亲手挥出去的一下：直接来源是他本人，伤害类型是原版的「玩家攻击」。
     *
     * <p>铁魔法很多法术、新生魔艺的全部伤害、荆棘反伤，直接来源也是玩家本人，但伤害类型都是各自的，
     * 靠这一条就能和真正的近战分开。
     *
     * @param player 攻击者
     * @param source 伤害源
     * @return 是近战挥砍返回 true
     */
    public static boolean isMeleeSwing(ServerPlayer player, DamageSource source) {
        return source.getDirectEntity() == player && source.is(DamageTypes.PLAYER_ATTACK);
    }

    /**
     * 这一下是不是「扫到 / 溅到」旁边的目标，而不是玩家真正点中的那个。
     *
     * <p>原版横扫和不少模组的溅射、连锁，用的伤害源和亲手打的那一下完全一样，
     * 只能靠「这一 tick 玩家点的到底是谁」来分（见 {@link MeleeSwingTracker}）。
     * 不分的话，每个被扫到的目标都会被当成一次完整挥砍：伤害倍率再乘一遍、
     * 经验再发一份、吸血和命中特效各触发一次——原版横扫本来只有 1 点余伤。
     *
     * @param player 玩家
     * @param source 伤害源
     * @param target 这次伤害的目标
     * @return 是余伤 / 溅射返回 true
     */
    public static boolean isSplashHit(ServerPlayer player, DamageSource source, LivingEntity target) {
        // 有调用记录的（Point Blank 的子弹、简易刀剑的技能、法术）伤害源和挥砍一样，但不是挥砍，谈不上余伤
        return isMeleeSwing(player, source) && !MeleeSwingTracker.isDirectTarget(player, target)
                && !DamageVerdict.of(source, target, player).claimed();
    }

}

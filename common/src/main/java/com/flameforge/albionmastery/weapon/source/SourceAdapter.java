package com.flameforge.albionmastery.weapon.source;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponCatalog;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.List;

// 实现类引用第三方模组的类，只能在 SourceGate 判定启用之后创建并登记
public interface SourceAdapter {

    String providerId();

    int order();

    // 和解析先后不是一回事：子弹、法术伤害源要先于按主手认的近战
    default int attributeOrder() {
        return order();
    }

    default boolean melee() {
        return WeaponKeys.isMeleeProvider(providerId());
    }

    default boolean usesVanillaMeleeAttributes() {
        return WeaponKeys.usesVanillaMeleeAttributes(providerId());
    }

    @Nullable
    ResolvedWeapon resolve(ItemStack stack, boolean splitMeleeByPack);

    @Nullable
    default ResolvedWeapon resolveFallback(ItemStack stack) {
        return null;
    }

    // resolveAll 已经拆过法术容器后，再解析「它自己是什么武器」时跳过
    default boolean spellSource() {
        return false;
    }

    // 不是本来源的容器返回 null；是容器但里面没东西返回空表，后面的来源不再问
    @Nullable
    default List<ResolvedWeapon> containerParts(ItemStack stack) {
        return null;
    }

    // 铁魔法的魔法书只能装在饰品栏里用，拿在手上不算武器
    default boolean excludeFromHandXp(ItemStack stack) {
        return false;
    }

    // 按人当时的状态判：坐在载具里用载具武器开火时，手上的枪不算
    default boolean excludeFromHandXp(ItemStack stack, ServerPlayer holder) {
        return excludeFromHandXp(stack);
    }

    default String catalogName() {
        return providerId();
    }

    default void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
    }

    default boolean catalogFromItems() {
        return false;
    }

    default ItemStack catalogStack(Item item) {
        return new ItemStack(item);
    }

    // 归本来源但认不出是哪件，返回武器为 null 的结论，后面的来源不再问
    @Nullable
    default Attribution attribute(HitContext hit) {
        return null;
    }

    // 默认是近战来源的口径：玩家亲手挥出去的一下，主手解析出来正是本来源
    default boolean handles(HitContext hit) {
        return melee() && hit.isMeleeSwing() && hit.heldIs(providerId());
    }

    // 主手、副手两组之外另发的组，如铁魔法选中的法术、甜蜜魔法法杖里选中的卷轴
    default void killXpGroups(ServerPlayer killer, double offhandRatio, List<KillXpGroup> out) {
    }

    // 别的来源的战斗处理器不再按自己的口径动它：Spell Engine 物理学派技能、Simply Swords 武器技能、Point Blank 子弹用的是原版近战、箭的伤害类型，
    // 不表态的话近战处理器会按主手武器再乘一遍倍率、再发一份命中经验；只在有正面证据（调用记录、施法现场）时表态，不能按「主手是本来源武器」表态
    default boolean claimsExclusively(HitContext hit) {
        return false;
    }

    default boolean ownsDamageSource(DamageSource source) {
        return false;
    }
}

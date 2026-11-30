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

/**
 * 一个武器来源在服务端（和两端共用的解析）里要回答的问题。
 *
 * <p>实现类引用第三方模组的类，只能在 {@link SourceGate} 判定启用之后创建并登记。
 */
public interface SourceAdapter {

    /** 存档里的来源 id，见 {@link WeaponKeys}。 */
    String providerId();

    /** 解析先后，数小的先问。 */
    int order();

    /** 伤害归属的先后，和解析的先后不是一回事（子弹、法术伤害源要先于按主手认的近战）。 */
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

    /** 所有来源都没认走时的兜底，按 {@link #order()} 依次问。 */
    @Nullable
    default ResolvedWeapon resolveFallback(ItemStack stack) {
        return null;
    }

    /** 法术来源：{@code resolveAll} 已经拆过法术容器后，再解析「它自己是什么武器」时跳过。 */
    default boolean spellSource() {
        return false;
    }

    /**
     * 法术容器拆出的各项。不是本来源的容器返回 null；是容器但里面什么都没有返回空表，
     * 后面的来源不再问。
     */
    @Nullable
    default List<ResolvedWeapon> containerParts(ItemStack stack) {
        return null;
    }

    /** 拿在手上不算武器的物品（铁魔法的魔法书只能装在饰品栏里用）。 */
    default boolean excludeFromHandXp(ItemStack stack) {
        return false;
    }

    /** 带上拿着它的人：按人当时的状态判（坐在载具里用载具武器开火时，手上的枪不算）。 */
    default boolean excludeFromHandXp(ItemStack stack, ServerPlayer holder) {
        return excludeFromHandXp(stack);
    }

    /** 列武器目录出错时日志里写的名字。 */
    default String catalogName() {
        return providerId();
    }

    /** 自己列武器目录的来源往 {@code out} 里加条目；按物品注册表扫的来源不用实现。 */
    default void catalog(MinecraftServer server, boolean splitMeleeByPack, List<WeaponCatalog.Entry> out) {
    }

    /** 武器目录由「遍历物品注册表、解析成本来源的收下」得来。 */
    default boolean catalogFromItems() {
        return false;
    }

    default ItemStack catalogStack(Item item) {
        return new ItemStack(item);
    }

    /**
     * 这一下算哪件武器（特化效果认武器用）。不归本来源管返回 null；归本来源但认不出是哪件，
     * 返回武器为 null 的结论，后面的来源不再问。
     */
    @Nullable
    default Attribution attribute(HitContext hit) {
        return null;
    }

    /**
     * 本来源的战斗处理器在这一下上会不会动（加伤、发命中经验）。默认是近战来源的口径：
     * 玩家亲手挥出去的一下，主手解析出来正是本来源。
     */
    default boolean handles(HitContext hit) {
        return melee() && hit.isMeleeSwing() && hit.heldIs(providerId());
    }

    /** 击杀经验在主手、副手两组之外另发的组（铁魔法选中的法术、甜蜜魔法法杖里选中的卷轴）。 */
    default void killXpGroups(ServerPlayer killer, double offhandRatio, List<KillXpGroup> out) {
    }

    /**
     * 这一下整个归本来源，别的来源的战斗处理器不再按自己的口径（主手武器之类）动它。
     * Spell Engine 物理学派的技能、Simply Swords 的武器技能、Point Blank 的子弹用的是原版近战、箭的伤害类型，
     * 不表态的话近战处理器会按主手（或 Better Combat 双持时的副手）武器再乘一遍倍率、再发一份命中经验。
     * 只在有正面证据（调用记录、施法现场）时表态，不能按「主手是本来源武器」表态。
     */
    default boolean claimsExclusively(HitContext hit) {
        return false;
    }

    /** 伤害源本身就是本来源的（法术伤害源这类，不看是谁打的）。 */
    default boolean ownsDamageSource(DamageSource source) {
        return false;
    }
}

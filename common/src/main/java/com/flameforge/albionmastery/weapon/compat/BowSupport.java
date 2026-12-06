package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.platform.PlatformData;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;

import javax.annotation.Nullable;
import com.flameforge.albionmastery.AmMod;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import com.flameforge.albionmastery.AMIds;
/**
 * 通用弓弩：所有继承原版 {@code BowItem} / {@code CrossbowItem} 的物品，不管来自哪个模组。
 *
 * <p>来源「弓弩」，大类两个：弓、弩；单件 = 物品。和剑一样是兜底来源，排在解析器最后，只用原版类。
 *
 * <p>箭是延迟命中的：射出去的时候拿的是弓，命中的时候手里可能已经换了东西。
 * 所以箭一出生就把「是哪把弓射的」记进箭的持久数据里（{@link #tagArrow}），
 * 命中时从箭上读（{@link #fromArrow}），不看手里。投出去的三叉戟也是 {@code AbstractArrow}，
 * 走同一套，只是记的来源是「近战武器」。
 */
public final class BowSupport {

    /** 弓的大类。 */
    public static final String TYPE_BOW = "bow";

    /** 弩的大类。 */
    public static final String TYPE_CROSSBOW = "crossbow";

    /** 箭的持久数据里记武器用的键。 */
    private static final String TAG_WEAPON = "albionmastery_weapon";

    /** Forge 约定的弓标签。 */
    private static final TagKey<Item> FORGE_BOWS = tag("forge", "tools/bows");

    /** Forge 约定的弩标签。 */
    private static final TagKey<Item> FORGE_CROSSBOWS = tag("forge", "tools/crossbows");

    // 匠魂的长弓、弩不继承原版弓弩类；Forge 上它另打了 forge:tools 标签，Fabric 版（Hephaestus）没打，
    // 只认得到它自己这两张表。上一级 ranged/bows 把弩也包进去了，不能用
    private static final TagKey<Item> TINKERS_CROSSBOWS = tag("tconstruct", "modifiable/ranged/crossbows");
    private static final TagKey<Item> TINKERS_LONGBOWS = tag("tconstruct", "modifiable/ranged/longbows");

    private BowSupport() {
    }

    /**
     * 这件物品是不是弓或弩。
     *
     * @param stack 物品
     * @return 是返回 true
     */
    public static boolean isBowOrCrossbow(ItemStack stack) {
        return typeOf(stack) != null;
    }

    /**
     * 物品 → 大类。
     *
     * <p>和近战一样：灾变的诅咒之弓继承的是 {@code ProjectileWeaponItem}，按类判定收不到。
     * 顺序是补录表（{@link WeaponOverrides}，内置 + 配置）→ 原版类 → {@code forge:tools/bows|crossbows} → 匠魂的远程表。
     *
     * @param stack 物品
     * @return 弓 / 弩；都不是返回 null
     */
    @Nullable
    public static String typeOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        if (WeaponOverrides.isExcluded(stack.getItem())) {
            return null;
        }
        String override = WeaponOverrides.typeOf(stack.getItem());
        if (override != null) {
            return switch (override) {
                case WeaponOverrides.CROSSBOW -> TYPE_CROSSBOW;
                case WeaponOverrides.BOW -> TYPE_BOW;
                // 补录成近战的物品不归弓弩
                default -> null;
            };
        }
        if (stack.getItem() instanceof CrossbowItem) {
            return TYPE_CROSSBOW;
        }
        if (stack.getItem() instanceof BowItem) {
            return TYPE_BOW;
        }
        if (stack.is(FORGE_CROSSBOWS)) {
            return TYPE_CROSSBOW;
        }
        if (stack.is(FORGE_BOWS)) {
            return TYPE_BOW;
        }
        if (stack.is(TINKERS_CROSSBOWS)) {
            return TYPE_CROSSBOW;
        }
        if (stack.is(TINKERS_LONGBOWS)) {
            return TYPE_BOW;
        }
        return null;
    }

    // 补录成弓弩、自己又不是弓弩类的物品（弹弓、投石索）：打出去的不是箭，弹丸出生时看手里拿的是不是它
    public static boolean isLauncher(ItemStack stack) {
        if (stack.isEmpty() || stack.getItem() instanceof ProjectileWeaponItem) {
            return false;
        }
        String type = WeaponOverrides.typeOf(stack.getItem());
        return WeaponOverrides.BOW.equals(type) || WeaponOverrides.CROSSBOW.equals(type);
    }

    /**
     * 拼一个物品标签键。
     *
     * @param namespace 命名空间
     * @param path      路径
     * @return 标签键
     */
    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, AMIds.of(namespace, path));
    }

    /**
     * 弓弩 → 武器。
     *
     * @param stack 物品
     * @return 武器；不是弓弩或没注册名返回 null
     */
    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        if (!isBowOrCrossbow(stack)) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        String type = typeOf(stack);
        if (type == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_BOW, id, type);
    }

    /**
     * 把射出这支箭的武器记到箭上。
     *
     * @param arrow  箭
     * @param weapon 武器
     */
    public static void tagArrow(Projectile arrow, ResolvedWeapon weapon) {
        CompoundTag tag = new CompoundTag();
        tag.putString("provider", weapon.providerId());
        tag.putString("id", weapon.weaponId().toString());
        tag.putString("type", weapon.type());
        PlatformData.get().entityData(arrow).put(TAG_WEAPON, tag);
    }

    /**
     * 从箭上读回射它的武器。
     *
     * @param arrow 箭
     * @return 武器；没记过返回 null
     */
    @Nullable
    public static ResolvedWeapon fromArrow(Projectile arrow) {
        CompoundTag data = PlatformData.get().entityData(arrow);
        if (!data.contains(TAG_WEAPON)) {
            return null;
        }
        CompoundTag tag = data.getCompound(TAG_WEAPON);
        ResourceLocation id = ResourceLocation.tryParse(tag.getString("id"));
        String type = tag.getString("type");
        String provider = tag.getString("provider");
        if (id == null || type.isEmpty() || provider.isEmpty()) {
            return null;
        }
        return ResolvedWeapon.of(provider, id, type);
    }
}

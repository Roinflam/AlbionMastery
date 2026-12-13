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
// 箭是延迟命中的，命中时手里可能已经换了东西，所以射出时把「哪把弓射的」记进箭的持久数据（tagArrow），命中时从箭上读（fromArrow）
// 投出去的三叉戟也是 AbstractArrow，走同一套，只是记的来源是近战武器
public final class BowSupport {

    public static final String TYPE_BOW = "bow";

    public static final String TYPE_CROSSBOW = "crossbow";

    private static final String TAG_WEAPON = "albionmastery_weapon";

    private static final TagKey<Item> FORGE_BOWS = tag("forge", "tools/bows");

    private static final TagKey<Item> FORGE_CROSSBOWS = tag("forge", "tools/crossbows");

    // 匠魂的长弓、弩不继承原版弓弩类；Forge 上它另打了 forge:tools 标签，Fabric 版（Hephaestus）没打，
    // 只认得到它自己这两张表。上一级 ranged/bows 把弩也包进去了，不能用
    private static final TagKey<Item> TINKERS_CROSSBOWS = tag("tconstruct", "modifiable/ranged/crossbows");
    private static final TagKey<Item> TINKERS_LONGBOWS = tag("tconstruct", "modifiable/ranged/longbows");

    private BowSupport() {
    }

    public static boolean isBowOrCrossbow(ItemStack stack) {
        return typeOf(stack) != null;
    }

    // 灾变的诅咒之弓继承的是 ProjectileWeaponItem，按类判定收不到
    // 顺序：补录表（WeaponOverrides）→ 原版类 → forge:tools/bows|crossbows → 匠魂的远程表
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

    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, AMIds.of(namespace, path));
    }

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

    public static void tagArrow(Projectile arrow, ResolvedWeapon weapon) {
        CompoundTag tag = new CompoundTag();
        tag.putString("provider", weapon.providerId());
        tag.putString("id", weapon.weaponId().toString());
        tag.putString("type", weapon.type());
        PlatformData.get().entityData(arrow).put(TAG_WEAPON, tag);
    }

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

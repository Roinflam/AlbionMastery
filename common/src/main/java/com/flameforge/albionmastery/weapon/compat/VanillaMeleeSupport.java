package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;

import javax.annotation.Nullable;
import com.flameforge.albionmastery.AmMod;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import com.flameforge.albionmastery.AMIds;
// 兜底来源，排在解析器最后：拔刀剑的刀也是 SwordItem，装了拔刀剑时它先认走
// 1.20.1 原版近战就这三类；三叉戟投出去走弓弩那边的投射物路径
public final class VanillaMeleeSupport {

    public static final String TYPE_SWORD = "sword";

    public static final String TYPE_AXE = "axe";

    public static final String TYPE_TRIDENT = "trident";

    public static final String TYPE_OTHER = "other";

    private static final TagKey<Item> FORGE_SWORDS = tag("forge", "tools/swords");

    private static final TagKey<Item> FORGE_AXES = tag("forge", "tools/axes");

    // 斧标签的单数拼法，灾变等模组用的是它
    private static final TagKey<Item> FORGE_AXE = tag("forge", "tools/axe");

    private static final TagKey<Item> FORGE_TRIDENTS = tag("forge", "tools/tridents");

    // 1.21 才进原版，但已经有模组在用
    private static final TagKey<Item> VANILLA_SWORDS = tag("minecraft", "swords");

    // 农夫乐事的刀继承的是挖掘工具，按类认不到；它的附属有的只打其中一个标签，所以都认
    private static final TagKey<Item> COMMON_KNIVES = tag("c", "tools/knives");
    private static final TagKey<Item> FORGE_KNIVES = tag("forge", "tools/knives");
    private static final TagKey<Item> FARMERS_KNIVES = tag("farmersdelight", "tools/knives");

    // 长矛核心 1.20.1 给矛打了原版剑标签、1.21.1 没打，脚本加的矛两边都不一定有标签，只有基类靠得住
    private static final ClassValue<Boolean> SPEAR_CORE = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null; c = c.getSuperclass()) {
                if (c.getName().equals("net.minecraft.spearcore.item.SpearItem")) {
                    return true;
                }
            }
            return false;
        }
    };

    private VanillaMeleeSupport() {
    }

    public static boolean isVanillaMelee(ItemStack stack) {
        return typeOf(stack) != null;
    }

    // 不只看物品类：灾变的武器全是 Cataclysm_Weapon_Item extends Item，匠魂是 ModifiableItem extends TieredItem，按类判定一件都收不到
    // 顺序：补录表（WeaponOverrides，内置 + 服主配置）→ 原版类 → 模组作者打的 forge:tools 下的标签
    // 三层都不中就不算近战，不去猜「有攻击力大概是武器」，否则镐子锄头和一堆有攻击力的道具会被收进树里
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
                case WeaponOverrides.SWORD -> TYPE_SWORD;
                case WeaponOverrides.AXE -> TYPE_AXE;
                case WeaponOverrides.TRIDENT -> TYPE_TRIDENT;
                case WeaponOverrides.OTHER -> TYPE_OTHER;
                // 补录成弓弩的物品不归近战，交给 BowSupport
                default -> null;
            };
        }
        if (stack.getItem() instanceof SwordItem) {
            return TYPE_SWORD;
        }
        if (stack.getItem() instanceof AxeItem) {
            return TYPE_AXE;
        }
        if (stack.getItem() instanceof TridentItem) {
            return TYPE_TRIDENT;
        }
        if (SPEAR_CORE.get(stack.getItem().getClass())) {
            return TYPE_OTHER;
        }
        if (stack.is(FORGE_SWORDS) || stack.is(VANILLA_SWORDS)) {
            return TYPE_SWORD;
        }
        if (stack.is(FORGE_AXES) || stack.is(FORGE_AXE)) {
            return TYPE_AXE;
        }
        if (stack.is(FORGE_TRIDENTS)) {
            return TYPE_TRIDENT;
        }
        if (stack.is(COMMON_KNIVES) || stack.is(FORGE_KNIVES) || stack.is(FARMERS_KNIVES)) {
            return TYPE_OTHER;
        }
        return null;
    }

    private static TagKey<Item> tag(String namespace, String path) {
        return TagKey.create(Registries.ITEM, AMIds.of(namespace, path));
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        String type = typeOf(stack);
        if (type == null) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (id == null) {
            return null;
        }
        return ResolvedWeapon.of(WeaponKeys.PROVIDER_VANILLA_MELEE, id, type);
    }
}

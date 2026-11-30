package com.flameforge.albionmastery.compat.simplyswords;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

/**
 * 简易刀剑的武器：命名空间 {@code simplyswords} 下的剑类物品，以及别的模组打进它种类标签的物品。
 * 类型照它自己判武器种类的顺序（WeaponImplicitRegistry.resolveWeaponType）：逐件登记 → 种类标签 → 物品名后缀，
 * 都不中归 {@code other}，规则见 {@link SimplySwordsKinds}。
 */
public final class SimplySwordsSupport {

    public static final String NAMESPACE = "simplyswords";

    private static final List<TagKey<Item>> KIND_TAGS = kindTags();

    private SimplySwordsSupport() {
    }

    private static List<TagKey<Item>> kindTags() {
        List<TagKey<Item>> tags = new ArrayList<>(SimplySwordsKinds.TAG_ORDER.size());
        for (String kind : SimplySwordsKinds.TAG_ORDER) {
            tags.add(TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(NAMESPACE, "implicit/" + kind)));
        }
        return tags;
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String type = typeOf(stack, id);
        return type == null ? null : ResolvedWeapon.of(WeaponKeys.PROVIDER_SIMPLY_SWORDS, id, type);
    }

    public static boolean isWeapon(ItemStack stack) {
        return !stack.isEmpty() && typeOf(stack, BuiltInRegistries.ITEM.getKey(stack.getItem())) != null;
    }

    @Nullable
    private static String typeOf(ItemStack stack, ResourceLocation id) {
        boolean own = NAMESPACE.equals(id.getNamespace());
        if (own) {
            String unique = SimplySwordsKinds.uniqueKind(id.getPath());
            if (unique != null) {
                return unique;
            }
        }
        for (int i = 0; i < KIND_TAGS.size(); i++) {
            if (stack.is(KIND_TAGS.get(i))) {
                return SimplySwordsKinds.TAG_ORDER.get(i);
            }
        }
        // 它自己的锻造台、宝石、符文板这些不是剑，不收
        if (!own || !(stack.getItem() instanceof SwordItem)) {
            return null;
        }
        return SimplySwordsKinds.kindOfOwnSword(id.getPath());
    }
}

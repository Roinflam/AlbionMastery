package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.flameforge.albionmastery.platform.Platform;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

// 继承 ArmorItem，或能穿进护甲槽且在该槽带非速度属性的物品；鞘翅、南瓜、头颅这类不带属性的不算
public final class ArmorSupport {

    public static final String TYPE_HEAD = "head";
    public static final String TYPE_CHEST = "chest";
    public static final String TYPE_LEGS = "legs";
    public static final String TYPE_FEET = "feet";

    public static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

    private static final Map<Item, Optional<EquipmentSlot>> PROBED = new ConcurrentHashMap<>();

    private ArmorSupport() {
    }

    public static boolean isArmor(ItemStack stack) {
        return slotOf(stack) != null;
    }

    @Nullable
    public static EquipmentSlot slotOf(ItemStack stack) {
        if (stack.isEmpty()) {
            return null;
        }
        Item item = stack.getItem();
        if (item instanceof ArmorItem armor) {
            // 1.21 的马铠、狼铠也是 ArmorItem，部位是 BODY
            EquipmentSlot slot = armor.getEquipmentSlot();
            return slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR ? slot : null;
        }
        return PROBED.computeIfAbsent(item, ignored -> Optional.ofNullable(probe(new ItemStack(item)))).orElse(null);
    }

    // 只看物品本身的属性，不走 getAttributeModifiers：NeoForge 上那会发属性事件，提示框改写又会回头解析这件物品
    @Nullable
    private static EquipmentSlot probe(ItemStack stack) {
        EquipmentSlot slot = Platform.get().equipmentSlot(stack);
        if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) {
            return null;
        }
        for (ItemAttributeModifiers.Entry entry : Platform.get().ownAttributeModifiers(stack).modifiers()) {
            if (entry.slot().test(slot) && !isSpeed(entry.attribute())) {
                return slot;
            }
        }
        return null;
    }

    public static boolean isSpeed(Holder<Attribute> attribute) {
        return attribute.unwrapKey().map(key -> key.location().getPath().contains("speed")).orElse(true);
    }

    public static String typeOf(EquipmentSlot slot) {
        return switch (slot) {
            case HEAD -> TYPE_HEAD;
            case CHEST -> TYPE_CHEST;
            case LEGS -> TYPE_LEGS;
            default -> TYPE_FEET;
        };
    }

    @Nullable
    public static ResolvedWeapon resolve(ItemStack stack) {
        EquipmentSlot slot = slotOf(stack);
        if (slot == null) {
            return null;
        }
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return id == null ? null : ResolvedWeapon.of(WeaponKeys.PROVIDER_ARMOR, id, typeOf(slot));
    }

    @Nullable
    public static ResolvedWeapon worn(ItemStack stack, EquipmentSlot slot) {
        return slotOf(stack) == slot ? resolve(stack) : null;
    }
}

package com.flameforge.albionmastery.weapon.compat;

import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 通用防具：继承原版 {@code ArmorItem} 的物品，以及能穿进护甲槽、在该槽带非速度属性的物品。
 * 类型按部位分（头盔 / 胸甲 / 护腿 / 靴子），单件 = 物品。鞘翅、南瓜、头颅这类不带属性的不算。
 */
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
            return armor.getEquipmentSlot();
        }
        return PROBED.computeIfAbsent(item, ignored -> Optional.ofNullable(probe(stack))).orElse(null);
    }

    // 读物品自带的默认属性，不走 stack.getAttributeModifiers：Forge 上那会发属性事件，提示框改写又会回头解析这件物品
    @Nullable
    private static EquipmentSlot probe(ItemStack stack) {
        EquipmentSlot slot = Mob.getEquipmentSlotForItem(stack);
        if (slot.getType() != EquipmentSlot.Type.ARMOR) {
            return null;
        }
        for (Map.Entry<Attribute, AttributeModifier> entry : stack.getItem().getDefaultAttributeModifiers(slot).entries()) {
            if (!isSpeed(entry.getKey())) {
                return slot;
            }
        }
        return null;
    }

    /** 名字里带 speed 的属性（移动、攻击、游泳、飞行速度）不吃防具加成。 */
    public static boolean isSpeed(Attribute attribute) {
        ResourceLocation id = BuiltInRegistries.ATTRIBUTE.getKey(attribute);
        return id == null || id.getPath().contains("speed");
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

    /** 穿在对应部位上的这件防具；部位不对（头盔拿在手里之类）返回 null。 */
    @Nullable
    public static ResolvedWeapon worn(ItemStack stack, EquipmentSlot slot) {
        return slotOf(stack) == slot ? resolve(stack) : null;
    }
}

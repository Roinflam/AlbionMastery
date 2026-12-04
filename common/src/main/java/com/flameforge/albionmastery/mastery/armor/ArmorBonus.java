package com.flameforge.albionmastery.mastery.armor;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.platform.Platform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.ArmorSupport;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 防具的基础加成：按专精比例放大这件防具自带的属性（速度类除外），以玩家身上的临时修饰符实现。
 *
 * <p>每个「部位 + 属性 + 运算方式」一个固定编号，换装、升级后重算，脱下即移除。
 * 修饰符是临时的，不进存档，登录、重生、换维度后重新挂。
 */
public final class ArmorBonus {

    private static final ResourceLocation SCAR_ID = ResourceLocation.fromNamespaceAndPath("albionmastery", "battle_scars");
    private static final ResourceLocation EMBER_ID = ResourceLocation.fromNamespaceAndPath("albionmastery", "ember_shield");

    private record Applied(Holder<Attribute> attribute, ResourceLocation id) {
    }

    private static final Map<UUID, Set<Applied>> APPLIED = new HashMap<>();
    private static final Set<UUID> DIRTY = new HashSet<>();

    private ArmorBonus() {
    }

    public static void markDirty(ServerPlayer player) {
        DIRTY.add(player.getUUID());
    }

    public static boolean consumeDirty(ServerPlayer player) {
        return DIRTY.remove(player.getUUID());
    }

    public static void refresh(ServerPlayer player) {
        MasteryData data = MasteryHelper.get(player);
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        SpecializationValues body = ArmorSpecs.values(player);
        Map<Applied, AttributeModifier> wanted = new HashMap<>();
        for (EquipmentSlot slot : ArmorSupport.SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            ResolvedWeapon piece = ArmorSupport.worn(stack, slot);
            if (piece == null) {
                continue;
            }
            double ratio = ArmorSpecs.bonusRatio(player, data, snapshot, piece, body);
            if (ratio <= 0.0D) {
                continue;
            }
            Map<String, Double> sums = new HashMap<>();
            Map<String, Holder<Attribute>> attributes = new HashMap<>();
            Map<String, AttributeModifier.Operation> operations = new HashMap<>();
            for (ItemAttributeModifiers.Entry entry : Platform.get().attributeModifiers(stack).modifiers()) {
                AttributeModifier modifier = entry.modifier();
                // 负面属性不是加成，不跟着放大
                if (!entry.slot().test(slot) || ArmorSupport.isSpeed(entry.attribute()) || modifier.amount() <= 0.0D) {
                    continue;
                }
                ResourceLocation attributeId = entry.attribute().unwrapKey().map(key -> key.location()).orElse(null);
                if (attributeId == null) {
                    continue;
                }
                String key = "armor/" + slot.getName() + "/" + attributeId.getNamespace() + "/" + attributeId.getPath()
                        + "/" + modifier.operation().getSerializedName();
                sums.merge(key, modifier.amount() * ratio, Double::sum);
                attributes.put(key, entry.attribute());
                operations.put(key, modifier.operation());
            }
            for (Map.Entry<String, Double> sum : sums.entrySet()) {
                ResourceLocation id = ResourceLocation.fromNamespaceAndPath("albionmastery", sum.getKey());
                wanted.put(new Applied(attributes.get(sum.getKey()), id),
                        new AttributeModifier(id, sum.getValue(), operations.get(sum.getKey())));
            }
        }

        Set<Applied> previous = APPLIED.getOrDefault(player.getUUID(), Set.of());
        for (Applied old : previous) {
            if (!wanted.containsKey(old)) {
                AttributeInstance instance = player.getAttribute(old.attribute());
                if (instance != null) {
                    instance.removeModifier(old.id());
                }
            }
        }
        Set<Applied> now = new HashSet<>();
        for (Map.Entry<Applied, AttributeModifier> entry : wanted.entrySet()) {
            AttributeInstance instance = player.getAttribute(entry.getKey().attribute());
            if (instance == null) {
                continue;
            }
            AttributeModifier modifier = entry.getValue();
            AttributeModifier existing = instance.getModifier(modifier.id());
            if (existing == null || Math.abs(existing.amount() - modifier.amount()) > 1.0E-6D
                    || existing.operation() != modifier.operation()) {
                if (existing != null) {
                    instance.removeModifier(modifier.id());
                }
                instance.addTransientModifier(modifier);
            }
            now.add(entry.getKey());
        }
        if (now.isEmpty()) {
            APPLIED.remove(player.getUUID());
        } else {
            APPLIED.put(player.getUUID(), now);
        }
        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    /** 战痕：总护甲乘一层比例。 */
    public static void setScarArmor(ServerPlayer player, double ratio) {
        setTransient(player, Attributes.ARMOR, SCAR_ID, ratio, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    /** 余烬护盾：1.21 的吸收值不能超过最大吸收属性（玩家默认 0），护盾量要先把上限抬上去。 */
    public static void setEmberCap(ServerPlayer player, double amount) {
        setTransient(player, Attributes.MAX_ABSORPTION, EMBER_ID, amount, AttributeModifier.Operation.ADD_VALUE);
    }

    private static void setTransient(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id,
                                     double amount, AttributeModifier.Operation operation) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(id);
        if (amount <= 0.0D) {
            if (existing != null) {
                instance.removeModifier(id);
            }
            return;
        }
        if (existing != null && Math.abs(existing.amount() - amount) <= 1.0E-6D) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(id);
        }
        instance.addTransientModifier(new AttributeModifier(id, amount, operation));
    }

    public static void forget(UUID player) {
        APPLIED.remove(player);
        DIRTY.remove(player);
    }

    public static void clear() {
        APPLIED.clear();
        DIRTY.clear();
    }
}

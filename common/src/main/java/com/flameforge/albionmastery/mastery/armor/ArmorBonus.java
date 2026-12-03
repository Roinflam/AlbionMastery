package com.flameforge.albionmastery.mastery.armor;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.ArmorSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * 防具的基础加成：按专精比例放大这件防具自带的属性（速度类除外），以玩家身上的临时修饰符实现。
 *
 * <p>每个「部位 + 属性 + 运算方式」一个固定 UUID，换装、升级后重算，脱下即移除。
 * 修饰符是临时的，不进存档，登录、重生、换维度后重新挂。
 */
public final class ArmorBonus {

    private static final String NAME = "albionmastery:armor_mastery";

    private static final UUID SCAR_ID = UUID.fromString("5b0f3c1e-8a47-4d2b-9c61-2e7f4a9d3b58");

    private record Applied(Attribute attribute, UUID id) {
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
            Map<String, Attribute> attributes = new HashMap<>();
            Map<String, AttributeModifier.Operation> operations = new HashMap<>();
            for (Map.Entry<Attribute, AttributeModifier> entry : stack.getAttributeModifiers(slot).entries()) {
                AttributeModifier modifier = entry.getValue();
                // 负面属性不是加成，不跟着放大
                if (ArmorSupport.isSpeed(entry.getKey()) || modifier.getAmount() <= 0.0D) {
                    continue;
                }
                ResourceLocation attributeId = BuiltInRegistries.ATTRIBUTE.getKey(entry.getKey());
                String key = slot.getName() + "/" + attributeId + "/" + modifier.getOperation().toValue();
                sums.merge(key, modifier.getAmount() * ratio, Double::sum);
                attributes.put(key, entry.getKey());
                operations.put(key, modifier.getOperation());
            }
            for (Map.Entry<String, Double> sum : sums.entrySet()) {
                UUID id = UUID.nameUUIDFromBytes(("albionmastery:armor/" + sum.getKey()).getBytes(StandardCharsets.UTF_8));
                wanted.put(new Applied(attributes.get(sum.getKey()), id),
                        new AttributeModifier(id, NAME, sum.getValue(), operations.get(sum.getKey())));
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
            AttributeModifier existing = instance.getModifier(modifier.getId());
            if (existing == null || Math.abs(existing.getAmount() - modifier.getAmount()) > 1.0E-6D
                    || existing.getOperation() != modifier.getOperation()) {
                if (existing != null) {
                    instance.removeModifier(modifier.getId());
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
        AttributeInstance instance = player.getAttribute(Attributes.ARMOR);
        if (instance == null) {
            return;
        }
        AttributeModifier existing = instance.getModifier(SCAR_ID);
        if (ratio <= 0.0D) {
            if (existing != null) {
                instance.removeModifier(SCAR_ID);
            }
            return;
        }
        if (existing != null && Math.abs(existing.getAmount() - ratio) <= 1.0E-6D) {
            return;
        }
        if (existing != null) {
            instance.removeModifier(SCAR_ID);
        }
        instance.addTransientModifier(new AttributeModifier(SCAR_ID, "albionmastery:battle_scars", ratio,
                AttributeModifier.Operation.MULTIPLY_TOTAL));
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

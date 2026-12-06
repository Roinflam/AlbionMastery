package com.flameforge.albionmastery.mastery.armor;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryData;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.compat.ArmorSupport;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import javax.annotation.Nullable;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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

    public static final int ALL_SLOTS = (1 << ArmorSupport.SLOTS.length) - 1;

    private static final String NAME = "albionmastery:armor_mastery";

    private static final UUID SCAR_ID = UUID.fromString("5b0f3c1e-8a47-4d2b-9c61-2e7f4a9d3b58");

    private record Applied(Attribute attribute, UUID id) {
    }

    private record Planned(Applied applied, AttributeModifier modifier) {
    }

    // 物品和标签按对象比：原地改标签会触发换装事件，那个部位标脏后重新读，这里不逐项比内容
    private record Piece(ItemStack stack, @Nullable CompoundTag tag, double ratio, List<Planned> planned) {
    }

    private static final Map<UUID, Set<Applied>> APPLIED = new HashMap<>();
    private static final Map<UUID, Piece[]> PIECES = new HashMap<>();
    private static final Map<UUID, Integer> DIRTY = new HashMap<>();

    private ArmorBonus() {
    }

    public static void markDirty(ServerPlayer player) {
        DIRTY.put(player.getUUID(), ALL_SLOTS);
    }

    public static void markDirty(ServerPlayer player, EquipmentSlot slot) {
        for (int index = 0; index < ArmorSupport.SLOTS.length; index++) {
            if (ArmorSupport.SLOTS[index] == slot) {
                DIRTY.merge(player.getUUID(), 1 << index, (old, bit) -> old | bit);
            }
        }
    }

    /** 标了脏的部位，按 {@link ArmorSupport#SLOTS} 的下标各占一位；没标过返回 0。 */
    public static int consumeDirty(ServerPlayer player) {
        Integer slots = DIRTY.remove(player.getUUID());
        return slots == null ? 0 : slots;
    }

    /**
     * @param stale 要重新读物品属性的部位（位含义同 {@link #consumeDirty}）；其余部位的物品对象和加成比例都没变时，
     *              沿用上次算好的修饰符
     */
    public static void refresh(ServerPlayer player, int stale) {
        MasteryData data = MasteryHelper.get(player);
        MasteryConfig.Snapshot snapshot = MasteryConfig.serverSnapshot();
        SpecializationValues body = ArmorSpecs.values(player);
        Piece[] pieces = PIECES.computeIfAbsent(player.getUUID(), id -> new Piece[ArmorSupport.SLOTS.length]);
        Map<Applied, AttributeModifier> wanted = new HashMap<>();
        for (int index = 0; index < ArmorSupport.SLOTS.length; index++) {
            EquipmentSlot slot = ArmorSupport.SLOTS[index];
            ItemStack stack = player.getItemBySlot(slot);
            ResolvedWeapon piece = ArmorSupport.worn(stack, slot);
            if (piece == null) {
                pieces[index] = null;
                continue;
            }
            double ratio = ArmorSpecs.bonusRatio(player, data, snapshot, piece, body);
            if (ratio <= 0.0D) {
                pieces[index] = null;
                continue;
            }
            Piece known = pieces[index];
            if ((stale & 1 << index) != 0 || known == null || known.stack() != stack
                    || known.tag() != stack.getTag() || known.ratio() != ratio) {
                known = new Piece(stack, stack.getTag(), ratio, plan(slot, stack, ratio));
                pieces[index] = known;
            }
            for (Planned planned : known.planned()) {
                wanted.put(planned.applied(), planned.modifier());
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

    private static List<Planned> plan(EquipmentSlot slot, ItemStack stack, double ratio) {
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
        List<Planned> planned = new ArrayList<>(sums.size());
        for (Map.Entry<String, Double> sum : sums.entrySet()) {
            UUID id = UUID.nameUUIDFromBytes(("albionmastery:armor/" + sum.getKey()).getBytes(StandardCharsets.UTF_8));
            planned.add(new Planned(new Applied(attributes.get(sum.getKey()), id),
                    new AttributeModifier(id, NAME, sum.getValue(), operations.get(sum.getKey()))));
        }
        return planned;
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
        PIECES.remove(player);
        DIRTY.remove(player);
    }

    public static void clear() {
        APPLIED.clear();
        PIECES.clear();
        DIRTY.clear();
    }
}

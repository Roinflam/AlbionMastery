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
 * <p>每个「部位 + 属性 + 运算方式」一个固定编号，换装、升级后重算，脱下即移除。
 * 修饰符是临时的，不进存档，登录、重生、换维度后重新挂。
 */
public final class ArmorBonus {

    public static final int ALL_SLOTS = (1 << ArmorSupport.SLOTS.length) - 1;

    private static final ResourceLocation SCAR_ID = ResourceLocation.fromNamespaceAndPath("albionmastery", "battle_scars");
    private static final ResourceLocation EMBER_ID = ResourceLocation.fromNamespaceAndPath("albionmastery", "ember_shield");

    private record Applied(Holder<Attribute> attribute, ResourceLocation id) {
    }

    private record Planned(Applied applied, AttributeModifier modifier) {
    }

    // 物品按对象比：原地改组件会触发换装事件，那个部位标脏后重新读，这里不逐项比内容
    private record Piece(ItemStack stack, double ratio, List<Planned> planned) {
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
            if ((stale & 1 << index) != 0 || known == null || known.stack() != stack || known.ratio() != ratio) {
                known = new Piece(stack, ratio, plan(slot, stack, ratio));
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

    private static List<Planned> plan(EquipmentSlot slot, ItemStack stack, double ratio) {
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
        List<Planned> planned = new ArrayList<>(sums.size());
        for (Map.Entry<String, Double> sum : sums.entrySet()) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("albionmastery", sum.getKey());
            planned.add(new Planned(new Applied(attributes.get(sum.getKey()), id),
                    new AttributeModifier(id, sum.getValue(), operations.get(sum.getKey()))));
        }
        return planned;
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
        PIECES.remove(player);
        DIRTY.remove(player);
    }

    public static void clear() {
        APPLIED.clear();
        PIECES.clear();
        DIRTY.clear();
    }
}

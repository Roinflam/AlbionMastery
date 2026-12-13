package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.platform.ClientPlatform;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;

// 只在客户端逻辑侧改：修饰符钩子只给物品堆、拿不到持有者，服务端判断不了该用谁的专精，
// 实际伤害由 MeleeCombatHandler 在服务端按同一套公式结算。只改主手的 ADD_VALUE，百分比类修饰符乘倍率语义会错。
public final class MasteryAttributeHandler {

    // NeoForge 的事件只给只读视图、改动走事件自己的方法，所以把「表」和「怎么改」分开传。
    // 语义照 NeoForge 事件：同一属性下修饰符 ID 唯一，add 遇到同 ID 不加，replace 原位替换、没有就追加。
    public interface ModifierAccess<T> {

        List<ItemAttributeModifiers.Entry> entries(T target);

        void add(T target, Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot);

        void replace(T target, Holder<Attribute> attribute, AttributeModifier modifier, EquipmentSlotGroup slot);
    }

    public static final ModifierAccess<List<ItemAttributeModifiers.Entry>> ENTRY_LIST = new ModifierAccess<>() {
        @Override
        public List<ItemAttributeModifiers.Entry> entries(List<ItemAttributeModifiers.Entry> target) {
            return target;
        }

        @Override
        public void add(List<ItemAttributeModifiers.Entry> target, Holder<Attribute> attribute,
                        AttributeModifier modifier, EquipmentSlotGroup slot) {
            if (indexOf(target, attribute, modifier.id()) < 0) {
                target.add(new ItemAttributeModifiers.Entry(attribute, modifier, slot));
            }
        }

        @Override
        public void replace(List<ItemAttributeModifiers.Entry> target, Holder<Attribute> attribute,
                            AttributeModifier modifier, EquipmentSlotGroup slot) {
            ItemAttributeModifiers.Entry entry = new ItemAttributeModifiers.Entry(attribute, modifier, slot);
            int index = indexOf(target, attribute, modifier.id());
            if (index >= 0) {
                target.set(index, entry);
            } else {
                target.add(entry);
            }
        }
    };

    private MasteryAttributeHandler() {
    }

    private static int indexOf(List<ItemAttributeModifiers.Entry> entries, Holder<Attribute> attribute,
                               ResourceLocation id) {
        for (int i = 0; i < entries.size(); i++) {
            ItemAttributeModifiers.Entry entry = entries.get(i);
            if (entry.attribute().equals(attribute) && entry.modifier().id().equals(id)) {
                return i;
            }
        }
        return -1;
    }

    // 不同来源看不同字段：近战看通用伤害，拔刀剑的属性栏对应刀身直接攻击。
    // 枪械的攻击力属性是枪托砸人的伤害，和专精加成无关，返回 1 不动它。
    private static double specDamageOf(ResolvedWeapon weapon) {
        SpecializationValues values = SpecializationEffects.forData(
                ClientMasteryCache.data(), weapon, ClientMasteryCache.snapshot());
        if (WeaponKeys.PROVIDER_SLASHBLADE.equals(weapon.providerId())) {
            // 刀身斩击实际吃的是「总伤害 × 刀身」两层，只乘刀身的话，把总伤害压低的特化显示得偏高
            return values.damage() * values.directDamage();
        }
        // 和服务端结算走同一张表（MeleeCombatHandler 也是查 isMeleeProvider）：
        // 两边用两套判断的话，新增近战来源时属性栏和实际伤害就对不上
        if (WeaponKeys.isMeleeProvider(weapon.providerId())) {
            return values.damage();
        }
        return 1.0D;
    }

    // 和原版 base_entity_reach 不同 ID，所以提示里显示成「+15% 实体交互距离」，不并进基础行
    private static final ResourceLocation REACH_DISPLAY_ID =
            ResourceLocation.fromNamespaceAndPath(AmMod.MOD_ID, "spec_reach_display");

    private static final ResourceLocation BASE_ENTITY_REACH_ID = ResourceLocation.withDefaultNamespace("base_entity_reach");

    // 只在客户端逻辑侧做：单人世界和开局域网的房主那里服务端线程也会走到这个钩子，
    // 那边的修饰符真会挂到实体上，改了攻击力会被放大两次（命中时还会再乘一次专精倍率）。
    public static <T> void rewrite(ItemStack stack, T modifiers, ModifierAccess<T> access) {
        if (!ClientPlatform.get().isClientLogicThread()) {
            return;
        }
        if (!MasteryConfig.CLIENT.overrideDamageDisplay.get()) {
            return;
        }
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return;
        }

        ResolvedWeapon weapon = MasteryClientBonus.resolve(stack);
        if (weapon == null) {
            return;
        }

        // 攻击力：特化也要算进来，疾风把伤害压到 65%、重压提到 160%，这些都是实打实生效的，
        // 属性栏却照着原始值显示，玩家会以为「选了没用」
        MasteryHelper.Bonus bonus = MasteryClientBonus.bonusFor(stack);
        if (bonus != null) {
            rescale(modifiers, access, player, Attributes.ATTACK_DAMAGE, bonus.multiplier() * specDamageOf(weapon));
        }

        // 攻速和攻击距离：这类近战的特化是挂在玩家属性上的（见 SpecMoveSpeed），
        // 原版属性栏只算物品自己的修饰符，看不到这一截，这里补上。
        // 判据和 SpecMoveSpeed 是同一张表，免得显示和实际挂的不是一回事
        if (WeaponKeys.usesVanillaMeleeAttributes(weapon.providerId())) {
            SpecializationValues values = SpecializationEffects.forData(
                    ClientMasteryCache.data(), weapon, ClientMasteryCache.snapshot());
            if (values.attackInterval() > 0.0D) {
                rescale(modifiers, access, player, Attributes.ATTACK_SPEED, 1.0D / values.attackInterval());
            }
            if (Math.abs(values.reach() - 1.0D) > 1.0E-6D) {
                access.add(modifiers, Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(REACH_DISPLAY_ID,
                        values.reach() - 1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL),
                        EquipmentSlotGroup.MAINHAND);
            }
        }
    }

    // 提示框把 ID 等于属性基础 ID 的项当基础行，改写时要保留原 ID，换了就会变成「+X 攻击伤害」。
    // 提示总值要等于实际的 (基础 + 加法项之和) * 倍率：每项都乘倍率，基础 * (倍率 - 1) 那一截只记一次，记在基础行上，没有基础行记在第一项上。
    private static <T> void rescale(T modifiers, ModifierAccess<T> access, LocalPlayer player,
                                    Holder<Attribute> attribute, double multiplier) {
        if (Math.abs(multiplier - 1.0D) <= 1.0E-6D) {
            return;
        }
        // 先拷一份再改：拿到的可能是视图，改写时底下的表会变
        List<ItemAttributeModifiers.Entry> additions = new ArrayList<>();
        ItemAttributeModifiers.Entry baseEntry = null;
        ResourceLocation baseId = baseIdOf(attribute);
        for (ItemAttributeModifiers.Entry entry : access.entries(modifiers)) {
            if (entry.attribute().equals(attribute) && entry.slot() == EquipmentSlotGroup.MAINHAND
                    && entry.modifier().operation() == AttributeModifier.Operation.ADD_VALUE) {
                additions.add(entry);
                if (baseEntry == null && entry.modifier().id().equals(baseId)) {
                    baseEntry = entry;
                }
            }
        }
        if (additions.isEmpty()) {
            return;
        }
        if (baseEntry == null) {
            baseEntry = additions.get(0);
        }
        double base = player.getAttributeBaseValue(attribute);
        for (ItemAttributeModifiers.Entry entry : additions) {
            double scaled = entry.modifier().amount() * multiplier;
            if (entry == baseEntry) {
                scaled += base * (multiplier - 1.0D);
            }
            access.replace(modifiers, attribute, new AttributeModifier(entry.modifier().id(), scaled,
                    AttributeModifier.Operation.ADD_VALUE), entry.slot());
        }
    }

    /** 照 NeoForge 的 {@code IAttributeExtension.getBaseId}，原版没有这个方法。 */
    @Nullable
    private static ResourceLocation baseIdOf(Holder<Attribute> attribute) {
        Attribute value = attribute.value();
        if (value == Attributes.ATTACK_DAMAGE.value()) {
            return Item.BASE_ATTACK_DAMAGE_ID;
        }
        if (value == Attributes.ATTACK_SPEED.value()) {
            return Item.BASE_ATTACK_SPEED_ID;
        }
        if (value == Attributes.ENTITY_INTERACTION_RANGE.value()) {
            return BASE_ENTITY_REACH_ID;
        }
        return null;
    }
}

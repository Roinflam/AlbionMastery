package com.flameforge.albionmastery.client;

import com.flameforge.albionmastery.config.MasteryConfig;
import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.MasteryHelper;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.platform.ClientPlatform;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import com.flameforge.albionmastery.weapon.ResolvedWeapon;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.google.common.collect.Multimap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

// 只在客户端改提示里的属性修饰符：钩子只给物品堆和装备槽、拿不到持有者，服务端不知道该用谁的专精；实际伤害由 MeleeCombatHandler 在服务端结算，公式相同。
// 只处理主手的 ADDITION：按百分比生效的修饰符（比如刀包里常见的移速加成）乘倍率语义会错。
public final class MasteryAttributeHandler {

    // Forge 的事件只给只读视图、增删要走事件自己的方法，Fabric 的回调直接给可改的表，所以把「表」和「怎么改」分开传。
    public interface ModifierAccess<T> {

        Collection<AttributeModifier> get(T target, Attribute attribute);

        void add(T target, Attribute attribute, AttributeModifier modifier);

        void remove(T target, Attribute attribute, AttributeModifier modifier);
    }

    public static final ModifierAccess<Multimap<Attribute, AttributeModifier>> MULTIMAP = new ModifierAccess<>() {
        @Override
        public Collection<AttributeModifier> get(Multimap<Attribute, AttributeModifier> target, Attribute attribute) {
            return target.get(attribute);
        }

        @Override
        public void add(Multimap<Attribute, AttributeModifier> target, Attribute attribute,
                        AttributeModifier modifier) {
            target.put(attribute, modifier);
        }

        @Override
        public void remove(Multimap<Attribute, AttributeModifier> target, Attribute attribute,
                           AttributeModifier modifier) {
            target.remove(attribute, modifier);
        }
    };

    private MasteryAttributeHandler() {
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

    private static final UUID REACH_DISPLAY_ID = UUID.fromString("9d3b6f2a-4c8e-4a1f-b7d5-0e2c8a6f4b19");

    // 只在客户端逻辑侧做：单人世界和局域网房主那里服务端线程也会走到这个钩子，那边算出的修饰符会真的挂到实体上，
    // 改了就会放大两次（服务端命中时还会再乘一次专精倍率），连拿着剑的怪都会吃到玩家的加成。
    public static <T> void rewrite(ItemStack stack, EquipmentSlot slot, T modifiers, ModifierAccess<T> access) {
        if (!ClientPlatform.get().isClientLogicThread()) {
            return;
        }
        if (!MasteryConfig.CLIENT.overrideDamageDisplay.get()) {
            return;
        }
        if (slot != EquipmentSlot.MAINHAND) {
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
                // 和实际挂的修饰符同一种算法，Forge 上属性栏显示成「+15% 实体交互距离」
                access.add(modifiers, PlatformAttributes.get().entityReach(), PlatformAttributes.get().reachModifier(
                        REACH_DISPLAY_ID, "albionmastery:spec_reach_display", values.reach()));
            }
        }
    }

    // 原版在主手攻击力、攻速这两行会把玩家基础值加进去一起显示，所以按「(基础 + 修饰) * 倍率 - 基础」换算，提示里的总值才是实际生效的值。
    // 百分比修饰符（比如刀包里常见的移速加成）不动，乘倍率语义就错了。
    private static <T> void rescale(T modifiers, ModifierAccess<T> access, LocalPlayer player, Attribute attribute,
                                    double multiplier) {
        if (Math.abs(multiplier - 1.0D) <= 1.0E-6D) {
            return;
        }
        Collection<AttributeModifier> current = access.get(modifiers, attribute);
        // 先拷一份再改，避免在遍历 Multimap 视图的同时修改它
        List<AttributeModifier> additions = new ArrayList<>();
        for (AttributeModifier modifier : current) {
            if (modifier.getOperation() == AttributeModifier.Operation.ADDITION) {
                additions.add(modifier);
            }
        }
        double base = player.getAttributeBaseValue(attribute);
        for (AttributeModifier modifier : additions) {
            access.remove(modifiers, attribute, modifier);
            double scaled = (base + modifier.getAmount()) * multiplier - base;
            access.add(modifiers, attribute, new AttributeModifier(
                    modifier.getId(), modifier.getName(), scaled, AttributeModifier.Operation.ADDITION));
        }
    }
}

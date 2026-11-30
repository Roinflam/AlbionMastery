package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.AMIds;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class FabricPlatformAttributes implements PlatformAttributes {

    private static boolean registered;

    /**
     * 玩家的默认属性表在模组入口之前就建好了，属性只能在第一次建表时当场注册；
     * 属性表按 Holder 查，所以登记拿到的 Holder 要交回给 {@link SpecVisualAttributes}。
     */
    public static synchronized void register() {
        if (registered) {
            return;
        }
        registered = true;
        for (SpecVisualAttributes.Entry entry : SpecVisualAttributes.ALL) {
            entry.bind(Registry.registerForHolder(BuiltInRegistries.ATTRIBUTE, AMIds.of(entry.path()), entry.attribute()));
        }
    }

    // 只有玩家会有特化，和 NeoForge 版一样只加给玩家
    public static void addToPlayer(AttributeSupplier.Builder builder) {
        register();
        for (SpecVisualAttributes.Entry entry : SpecVisualAttributes.ALL) {
            builder.add(entry.get());
        }
    }

    @Override
    public net.minecraft.core.Holder<Attribute> drawSpeed() {
        return SpecVisualAttributes.DRAW_SPEED.get();
    }

    @Override
    public net.minecraft.core.Holder<Attribute> meleeSpeed() {
        return SpecVisualAttributes.MELEE_SPEED.get();
    }

    @Override
    public net.minecraft.core.Holder<Attribute> reloadSpeed() {
        return SpecVisualAttributes.RELOAD_SPEED.get();
    }

    @Override
    public net.minecraft.core.Holder<Attribute> castSpeed() {
        return SpecVisualAttributes.CAST_SPEED.get();
    }

    @Override
    public net.minecraft.core.Holder<Attribute> entityReach() {
        return Attributes.ENTITY_INTERACTION_RANGE;
    }

    @Override
    public AttributeModifier reachModifier(ResourceLocation id, double multiplier) {
        return new AttributeModifier(id, multiplier - 1.0D, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }
}

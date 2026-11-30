package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

public final class NeoForgePlatformAttributes implements PlatformAttributes {

    @Override
    public net.minecraft.core.Holder<Attribute> drawSpeed() {
        return SpecVisualAttributes.DRAW_SPEED;
    }

    @Override
    public net.minecraft.core.Holder<Attribute> meleeSpeed() {
        return SpecVisualAttributes.MELEE_SPEED;
    }

    @Override
    public net.minecraft.core.Holder<Attribute> reloadSpeed() {
        return SpecVisualAttributes.RELOAD_SPEED;
    }

    @Override
    public net.minecraft.core.Holder<Attribute> castSpeed() {
        return SpecVisualAttributes.CAST_SPEED;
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

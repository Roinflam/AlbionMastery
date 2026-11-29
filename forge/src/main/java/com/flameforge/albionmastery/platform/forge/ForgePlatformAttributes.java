package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.common.ForgeMod;

import java.util.UUID;

public final class ForgePlatformAttributes implements PlatformAttributes {

    @Override
    public Attribute drawSpeed() {
        return SpecVisualAttributes.DRAW_SPEED.get();
    }

    @Override
    public Attribute meleeSpeed() {
        return SpecVisualAttributes.MELEE_SPEED.get();
    }

    @Override
    public Attribute reloadSpeed() {
        return SpecVisualAttributes.RELOAD_SPEED.get();
    }

    @Override
    public Attribute castSpeed() {
        return SpecVisualAttributes.CAST_SPEED.get();
    }

    @Override
    public Attribute entityReach() {
        return ForgeMod.ENTITY_REACH.get();
    }

    @Override
    public AttributeModifier reachModifier(UUID id, String name, double multiplier) {
        return new AttributeModifier(id, name, multiplier - 1.0D, AttributeModifier.Operation.MULTIPLY_TOTAL);
    }
}

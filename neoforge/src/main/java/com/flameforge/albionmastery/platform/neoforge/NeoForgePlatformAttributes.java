package com.flameforge.albionmastery.platform.neoforge;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class NeoForgePlatformAttributes implements PlatformAttributes {

    private static final DeferredRegister<Attribute> REGISTRY =
            DeferredRegister.create(Registries.ATTRIBUTE, AlbionMastery.MOD_ID);

    private static final DeferredHolder<Attribute, Attribute> DRAW_SPEED = register(SpecVisualAttributes.DRAW_SPEED);
    private static final DeferredHolder<Attribute, Attribute> MELEE_SPEED = register(SpecVisualAttributes.MELEE_SPEED);
    private static final DeferredHolder<Attribute, Attribute> RELOAD_SPEED = register(SpecVisualAttributes.RELOAD_SPEED);
    private static final DeferredHolder<Attribute, Attribute> CAST_SPEED = register(SpecVisualAttributes.CAST_SPEED);

    private static DeferredHolder<Attribute, Attribute> register(SpecVisualAttributes.Entry entry) {
        DeferredHolder<Attribute, Attribute> holder = REGISTRY.register(entry.path(), entry::attribute);
        entry.bind(holder);
        return holder;
    }

    public static void register(IEventBus modBus) {
        REGISTRY.register(modBus);
    }

    // 只有玩家会有特化，别的生物不加
    public static void onAttributeModification(EntityAttributeModificationEvent event) {
        for (SpecVisualAttributes.Entry entry : SpecVisualAttributes.ALL) {
            event.add(EntityType.PLAYER, entry.get());
        }
    }

    @Override
    public net.minecraft.core.Holder<Attribute> drawSpeed() {
        return DRAW_SPEED;
    }

    @Override
    public net.minecraft.core.Holder<Attribute> meleeSpeed() {
        return MELEE_SPEED;
    }

    @Override
    public net.minecraft.core.Holder<Attribute> reloadSpeed() {
        return RELOAD_SPEED;
    }

    @Override
    public net.minecraft.core.Holder<Attribute> castSpeed() {
        return CAST_SPEED;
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

package com.flameforge.albionmastery.platform.forge;

import com.flameforge.albionmastery.AlbionMastery;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.event.entity.EntityAttributeModificationEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.UUID;

public final class ForgePlatformAttributes implements PlatformAttributes {

    private static final DeferredRegister<Attribute> REGISTRY =
            DeferredRegister.create(ForgeRegistries.ATTRIBUTES, AlbionMastery.MOD_ID);

    private static final RegistryObject<Attribute> DRAW_SPEED = register(SpecVisualAttributes.DRAW_SPEED);
    private static final RegistryObject<Attribute> MELEE_SPEED = register(SpecVisualAttributes.MELEE_SPEED);
    private static final RegistryObject<Attribute> RELOAD_SPEED = register(SpecVisualAttributes.RELOAD_SPEED);
    private static final RegistryObject<Attribute> CAST_SPEED = register(SpecVisualAttributes.CAST_SPEED);

    private static RegistryObject<Attribute> register(SpecVisualAttributes.Entry entry) {
        return REGISTRY.register(entry.path(), entry);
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
    public Attribute drawSpeed() {
        return DRAW_SPEED.get();
    }

    @Override
    public Attribute meleeSpeed() {
        return MELEE_SPEED.get();
    }

    @Override
    public Attribute reloadSpeed() {
        return RELOAD_SPEED.get();
    }

    @Override
    public Attribute castSpeed() {
        return CAST_SPEED.get();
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

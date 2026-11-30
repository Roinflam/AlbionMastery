package com.flameforge.albionmastery.platform.fabric;

import com.flameforge.albionmastery.AmMod;
import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.platform.PlatformAttributes;
import com.jamieswhiteshirt.reachentityattributes.ReachEntityAttributes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;

import java.util.UUID;

public final class FabricPlatformAttributes implements PlatformAttributes {

    // 原版的实体交互距离，reach-entity-attributes 的距离属性是在它上面加的值
    private static final double DEFAULT_ENTITY_REACH = 3.0D;

    /** 主入口调一次。玩家属性表由 Mixin 加，这里只登记注册名（存档和同步包按注册名认属性）。 */
    public static void register() {
        for (SpecVisualAttributes.Entry entry : SpecVisualAttributes.ALL) {
            Registry.register(BuiltInRegistries.ATTRIBUTE, new ResourceLocation(AmMod.MOD_ID, entry.path()), entry.get());
        }
    }

    // 玩家的默认属性表在模组入口之前就建好了，只能在建表的地方加
    public static void addToPlayer(AttributeSupplier.Builder builder) {
        for (SpecVisualAttributes.Entry entry : SpecVisualAttributes.ALL) {
            builder.add(entry.get());
        }
    }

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
        return ReachEntityAttributes.ATTACK_RANGE;
    }

    @Override
    public AttributeModifier reachModifier(UUID id, String name, double multiplier) {
        return new AttributeModifier(id, name, (multiplier - 1.0D) * DEFAULT_ENTITY_REACH,
                AttributeModifier.Operation.ADDITION);
    }
}

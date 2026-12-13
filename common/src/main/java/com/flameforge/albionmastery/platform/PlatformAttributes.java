package com.flameforge.albionmastery.platform;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

// 属性在注册完成之后才能取，模组构造阶段不要调。
public interface PlatformAttributes {

    static PlatformAttributes get() {
        return Holder.INSTANCE;
    }

    // 同时是拉弦计时本身的倍速
    net.minecraft.core.Holder<Attribute> drawSpeed();

    net.minecraft.core.Holder<Attribute> meleeSpeed();

    net.minecraft.core.Holder<Attribute> reloadSpeed();

    net.minecraft.core.Holder<Attribute> castSpeed();

    net.minecraft.core.Holder<Attribute> entityReach();

    // 1.21.1 上是原版属性的「乘总值」
    AttributeModifier reachModifier(ResourceLocation id, double multiplier);

    final class Holder {
        static final PlatformAttributes INSTANCE = Services.load(PlatformAttributes.class);

        private Holder() {
        }
    }
}

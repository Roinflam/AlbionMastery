package com.flameforge.albionmastery.platform;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.UUID;

// 属性在注册完成之后才能取，模组构造阶段不要调
public interface PlatformAttributes {

    static PlatformAttributes get() {
        return Holder.INSTANCE;
    }

    // 同时是拉弦计时本身的倍速
    Attribute drawSpeed();

    Attribute meleeSpeed();

    Attribute reloadSpeed();

    Attribute castSpeed();

    Attribute entityReach();

    // Forge 上是乘总值；属性本身是加值的平台，按默认距离换算成加值
    AttributeModifier reachModifier(UUID id, String name, double multiplier);

    final class Holder {
        static final PlatformAttributes INSTANCE = Services.load(PlatformAttributes.class);

        private Holder() {
        }
    }
}

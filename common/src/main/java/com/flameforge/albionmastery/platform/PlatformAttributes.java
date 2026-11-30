package com.flameforge.albionmastery.platform;

import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

import java.util.UUID;

/**
 * 本模组注册的四个动作速度属性，以及加载器各自的「实体交互距离」属性。
 * 属性在注册完成之后才能取，模组构造阶段不要调。
 */
public interface PlatformAttributes {

    static PlatformAttributes get() {
        return Holder.INSTANCE;
    }

    /** 拉弓画面倍速，同时是拉弦计时本身的倍速。 */
    Attribute drawSpeed();

    /** 近战附属的挥砍动画倍速。 */
    Attribute meleeSpeed();

    /** TACZ 换弹动画倍速。 */
    Attribute reloadSpeed();

    /** 施法动画倍速。 */
    Attribute castSpeed();

    /** 能打到多远的实体（准星选中实体的距离也跟着它）。 */
    Attribute entityReach();

    /**
     * 让 {@link #entityReach()} 变成原来 {@code multiplier} 倍的修饰符。
     * Forge 上是「乘总值」；属性本身是加值、没有乘法语义的平台按默认距离换算成加值。
     */
    AttributeModifier reachModifier(UUID id, String name, double multiplier);

    final class Holder {
        static final PlatformAttributes INSTANCE = Services.load(PlatformAttributes.class);

        private Holder() {
        }
    }
}

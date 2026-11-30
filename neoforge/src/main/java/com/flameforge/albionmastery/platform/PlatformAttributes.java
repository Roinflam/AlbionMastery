package com.flameforge.albionmastery.platform;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;

/**
 * 本模组注册的四个动作速度属性，以及「实体交互距离」属性（1.21.1 两个平台都是原版的）。
 * 属性在注册完成之后才能取，模组构造阶段不要调。
 */
public interface PlatformAttributes {

    static PlatformAttributes get() {
        return Holder.INSTANCE;
    }

    /** 拉弓画面倍速，同时是拉弦计时本身的倍速。 */
    net.minecraft.core.Holder<Attribute> drawSpeed();

    /** 近战附属的挥砍动画倍速。 */
    net.minecraft.core.Holder<Attribute> meleeSpeed();

    /** TACZ 换弹动画倍速。 */
    net.minecraft.core.Holder<Attribute> reloadSpeed();

    /** 施法动画倍速。 */
    net.minecraft.core.Holder<Attribute> castSpeed();

    /** 能打到多远的实体（准星选中实体的距离也跟着它）。 */
    net.minecraft.core.Holder<Attribute> entityReach();

    /**
     * 让 {@link #entityReach()} 变成原来 {@code multiplier} 倍的修饰符。
     * 1.21.1 上是原版属性的「乘总值」。
     */
    AttributeModifier reachModifier(ResourceLocation id, double multiplier);

    final class Holder {
        static final PlatformAttributes INSTANCE = Services.load(PlatformAttributes.class);

        private Holder() {
        }
    }
}

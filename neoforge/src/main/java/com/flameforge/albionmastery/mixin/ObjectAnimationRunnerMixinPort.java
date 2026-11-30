package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.IAnimationSpeed;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 非官方移植的 1.1.6 / 1.1.8 还是 1.1.x 的写法：{@code run()}、{@code update()}、{@code updateSoundOnly()}
 * 各取一次 {@code System.nanoTime()}，共用 lastUpdateNs，三处都换成按倍速走的虚拟时间。
 * 倍速本身由共用的 {@code ObjectAnimationRunnerMixin} 在造 Runner 时定好，1.2 起的取时方式也在那边。
 */
@Mixin(ObjectAnimationRunner.class)
public abstract class ObjectAnimationRunnerMixinPort {

    @Shadow
    public abstract boolean isTransitioning();

    @Shadow
    public abstract ObjectAnimationRunner getTransitionTo();

    @Unique
    private boolean albionmastery$clockFresh = true;

    @Unique
    private long albionmastery$lastReal;

    @Unique
    private long albionmastery$lastVirtual;

    @ModifyExpressionValue(
            method = {"run()V", "update(Z)V", "updateSoundOnly()V"},
            at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J"),
            require = 0
    )
    private long albionmastery$scaleAnimationTime(long real) {
        if (this.albionmastery$clockFresh) {
            // 第一次对齐真实时间，还没开始播的动画和别的 Runner 站在同一条起跑线上
            this.albionmastery$clockFresh = false;
            this.albionmastery$lastReal = real;
            this.albionmastery$lastVirtual = real;
            return real;
        }
        long delta = real - this.albionmastery$lastReal;
        this.albionmastery$lastReal = real;
        if (delta > 0L) {
            double speed = this.albionmastery$effectiveSpeed11x();
            this.albionmastery$lastVirtual += speed == 1.0D ? delta : (long) (delta * speed);
        }
        return this.albionmastery$lastVirtual;
    }

    // 过渡中用要转过去的那段动画的倍速，和共用那份一致
    @Unique
    private double albionmastery$effectiveSpeed11x() {
        if (this.isTransitioning() && this.getTransitionTo() instanceof IAnimationSpeed next) {
            return next.albionmastery$speed();
        }
        return (Object) this instanceof IAnimationSpeed self ? self.albionmastery$speed() : 1.0D;
    }
}

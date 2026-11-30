package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.AnimationSpeeds;
import com.flameforge.albionmastery.client.IAnimationSpeed;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * TACZ 1.1.x 的动画倍速。这几版 {@code run()}、{@code update()}、{@code updateSoundOnly()} 各取一次
 * {@code System.nanoTime()}，三处都换成虚拟时间；只换 {@code update} 的话动画一开始播基准时间就是错的。
 * 倍速本身由共用的 {@code ObjectAnimationRunnerMixin} 在造 Runner 时定好，1.2 起的取时方式也在那边。
 */
@Mixin(value = ObjectAnimationRunner.class, remap = false)
public abstract class ObjectAnimationRunnerMixin11x {

    @Shadow
    public abstract boolean isTransitioning();

    @Shadow
    public abstract ObjectAnimationRunner getTransitionTo();

    @Unique
    private final AnimationSpeeds.VirtualClock albionmastery$clock11x = new AnimationSpeeds.VirtualClock();

    @ModifyExpressionValue(
            method = {"run()V", "update(Z)V", "updateSoundOnly()V"},
            at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J"),
            require = 0
    )
    private long albionmastery$scaleAnimationTime(long original) {
        return this.albionmastery$clock11x.advance(original, this.albionmastery$effectiveSpeed11x());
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

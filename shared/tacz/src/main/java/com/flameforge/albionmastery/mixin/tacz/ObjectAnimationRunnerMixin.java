package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.client.AnimationSpeeds;
import com.flameforge.albionmastery.client.IAnimationSpeed;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.api.client.animation.ObjectAnimation;
import com.tacz.guns.api.client.animation.ObjectAnimationRunner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ObjectAnimationRunner 靠 nanoTime 前后差值推进进度；1.2 起 run()、update()、updateSoundOnly() 都走 elapsedSinceLastUpdate()
// 在它的返回值上乘倍速；倍速每段动画各自一份，Runner 造出来时定一次（animation 字段是 final，一个 Runner 只对应一段动画），换弹加速时别的在跑的动画不会跟着抖
// 用 MixinExtras 改返回值 / 表达式值，和别的模组挂在同一处会串成链各乘各的；注入不上只是动画不变速，require = 0 不影响启动
@Mixin(value = ObjectAnimationRunner.class)
public abstract class ObjectAnimationRunnerMixin implements IAnimationSpeed {

    @Shadow
    public abstract boolean isTransitioning();

    @Shadow
    public abstract ObjectAnimationRunner getTransitionTo();

    @Unique
    private double albionmastery$speed = 1.0D;

    @Inject(method = "<init>(Lcom/tacz/guns/api/client/animation/ObjectAnimation;)V",
            at = @At("TAIL"), require = 0, expect = 1)
    private void albionmastery$classify(ObjectAnimation animation, CallbackInfo ci) {
        this.albionmastery$speed = AnimationSpeeds.speedForNewClip(animation == null ? null : animation.name);
    }

    @Override
    public double albionmastery$speed() {
        return this.albionmastery$speed;
    }

    // TACZ 1.2 起三个方法不再各取 nanoTime，改成共用 elapsedSinceLastUpdate()；1.1.x 的取时在 forge 模块的
    // ObjectAnimationRunnerMixin11x
    @ModifyReturnValue(method = "elapsedSinceLastUpdate()J", at = @At("RETURN"), require = 0)
    private long albionmastery$scaleElapsed(long elapsed) {
        double speed = this.albionmastery$effectiveSpeed();
        return speed == 1.0D ? elapsed : Math.round(elapsed * speed);
    }

    // 正在过渡时用「要转过去的那段动画」的倍速：这段的进度已经冻住，时钟只推混合进度，玩家看到的是新动作的起手，快动作的起手就该快
    @Unique
    private double albionmastery$effectiveSpeed() {
        if (this.isTransitioning()) {
            ObjectAnimationRunner to = this.getTransitionTo();
            if (to instanceof IAnimationSpeed next) {
                return next.albionmastery$speed();
            }
        }
        return this.albionmastery$speed;
    }
}

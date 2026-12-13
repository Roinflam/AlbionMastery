package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.client.AnimationSpeeds;
import com.tacz.guns.api.client.animation.statemachine.AnimationStateMachine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// 动画名是枪包定的，不能当分类依据；动画都是被状态机输入驱动的（reload、blot、shoot、近战附属的 attack_left / attack_right）
// 所以处理输入期间把输入名记在栈上，新起的动画能问到是谁触发的
// 用栈：lua 脚本处理一个输入时会再触发别的输入；update 开头再清一次，万一处理中途抛异常漏了出栈，残留的输入名会把后面的动画归错类
// 基类同时覆盖枪和近战附属的刀（LuaAnimationStateMachine 没覆写 trigger），注不上只是动画不变速
@Mixin(value = AnimationStateMachine.class)
public abstract class AnimationTriggerMixin {

    @Inject(method = "trigger(Ljava/lang/String;)V", at = @At("HEAD"), require = 0)
    private void albionmastery$pushInput(String input, CallbackInfo ci) {
        AnimationSpeeds.pushInput(input);
    }

    @Inject(method = "trigger(Ljava/lang/String;)V", at = @At("RETURN"), require = 0)
    private void albionmastery$popInput(String input, CallbackInfo ci) {
        AnimationSpeeds.popInput();
    }

    @Inject(method = "update()V", at = @At("HEAD"), require = 0)
    private void albionmastery$clearInputs(CallbackInfo ci) {
        AnimationSpeeds.clearInputs();
    }
}

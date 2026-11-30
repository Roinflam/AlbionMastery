package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.resource.pojo.data.gun.BurstData;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 点射最短间隔，只在 {@code GunBurstRateMixin}、{@code GunAnimationContextMixin} 登记了射手的那段调用里缩放。
 * 客户端开火判断和开火脚本里的两处调用点各自另有缩放（{@code LocalBurstRateMixin}、{@code GunScriptBurstMixin}），
 * 那两处不在登记范围里，不会乘两遍。
 */
@Mixin(value = BurstData.class)
public abstract class BurstDataMixin {

    @ModifyReturnValue(method = "getMinInterval()D", at = @At("RETURN"), require = 0)
    private double albionmastery$minInterval(double interval) {
        LivingEntity shooter = GunRateScaling.current();
        return shooter == null ? interval : GunRateScaling.scaleSeconds(shooter, interval);
    }
}

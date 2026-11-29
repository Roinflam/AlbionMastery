package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.client.weapon.TaczSoundScaling;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * TACZ 1.2 起枪包写死音量 / 音调时，在 {@code SoundData.resolve*} 的结果上补乘 {@code GunSoundMixin120} 记下的倍率。
 * 枪包没写时用的是传进来的值，外层已经乘过，不能再乘。
 *
 * <p>目标按名字写：编译用的 TACZ 里还没有这个类。只在 1.2 档放行。
 */
@Mixin(targets = "com.tacz.guns.client.resource.pojo.display.SoundData", remap = false)
public abstract class GunSoundDataMixin {

    @Shadow
    public abstract boolean hasVolume();

    @Shadow
    public abstract boolean hasPitch();

    @ModifyReturnValue(method = "resolveVolume(Lnet/minecraft/util/RandomSource;F)F", at = @At("RETURN"), require = 0)
    private float albionmastery$packVolume(float resolved) {
        float factor = TaczSoundScaling.takeVolume();
        return hasVolume() && factor != 1.0F ? resolved * factor : resolved;
    }

    @ModifyReturnValue(method = "resolvePitch(Lnet/minecraft/util/RandomSource;F)F", at = @At("RETURN"), require = 0)
    private float albionmastery$packPitch(float resolved) {
        float factor = TaczSoundScaling.takePitch();
        return hasPitch() && factor != 1.0F ? resolved * factor : resolved;
    }
}

package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.tacz.guns.client.event.CameraSetupEvent;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// TACZ 每次开枪在客户端 CameraSetupEvent.initialCameraRecoil 里生成镜头后座曲线，俯仰、偏航各调一次 genXxxSplineFunction(修正系数)
// 这个系数就是后座总倍率（配件、趴下都往这里乘），再乘特化的后座倍率；只对本地玩家生效，纯客户端类
// 优先级 500（默认 1000，小的先应用）：别的模组对同一调用用 @Redirect 时，它先应用的话这里的 @ModifyArg 看到的是静态替身 (GunRecoil, float)，
// 下标 0 对不上类型，注入失败、TACZ 加载不起来；先插这边只改参数，原调用还在，对方再 Redirect 也照样能换掉
@Mixin(value = CameraSetupEvent.class, priority = 500)
public abstract class GunRecoilMixin {

    @ModifyArg(
            method = "initialCameraRecoil(Lcom/tacz/guns/api/event/common/GunFireEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genPitchSplineFunction(F)"
                    + "Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),
            index = 0,
            require = 0,
            expect = 1
    )
    private static float albionmastery$pitchRecoil(float modifier) {
        return (float) (modifier * albionmastery$recoilFactor());
    }

    @ModifyArg(
            method = "initialCameraRecoil(Lcom/tacz/guns/api/event/common/GunFireEvent;)V",
            at = @At(value = "INVOKE", target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoil;genYawSplineFunction(F)"
                    + "Lorg/apache/commons/math3/analysis/polynomials/PolynomialSplineFunction;"),
            index = 0,
            require = 0,
            expect = 1
    )
    private static float albionmastery$yawRecoil(float modifier) {
        return (float) (modifier * albionmastery$recoilFactor());
    }

    private static double albionmastery$recoilFactor() {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            return 1.0D;
        }
        return SpecializationEffects.forStack(player, player.getMainHandItem()).recoil();
    }
}

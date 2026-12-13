package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.gameplay.LocalPlayerAim;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// 客户端自己也推进一份瞄准进度（clientAimingProgress），镜头、准星、持枪动画都按它走，算法和服务端 LivingEntityAim 一样
// 在 getAlphaProgress 那次 Math.max(0, aimTime) 上乘同一个倍率，保证画面开镜完时服务端也认为开镜完了
// 纯客户端类，只放在 mixins.json 的 client 段
@Mixin(value = LocalPlayerAim.class)
public abstract class LocalAimMixin {

    @Shadow
    @Final
    private LocalPlayer player;

    @ModifyExpressionValue(
            method = "getAlphaProgress(Lcom/tacz/guns/resource/pojo/data/gun/GunData;)F",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"),
            require = 0,
            expect = 1
    )
    private float albionmastery$adsTime(float aimTime) {
        double factor = SpecializationEffects.forStack(this.player, this.player.getMainHandItem()).adsTime();
        return factor == 1.0D ? aimTime : (float) (aimTime * factor);
    }
}

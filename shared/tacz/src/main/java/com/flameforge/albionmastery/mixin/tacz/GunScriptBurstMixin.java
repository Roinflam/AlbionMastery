package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// 点射内每发之间的间隔（burst_shoot_interval）和脚本查询的射击间隔都在这个脚本 API 里读，和 GunBurstRateMixin 缩放的是同一个倍率
@Mixin(value = ModernKineticGunScriptAPI.class)
public abstract class GunScriptBurstMixin {

    @Shadow
    private LivingEntity shooter;

    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getBurstShootInterval()J"),
            require = 0, expect = 1
    )
    private long albionmastery$burstShootInterval(long interval) {
        return GunRateScaling.scaleMillis(this.shooter, interval);
    }

    @ModifyExpressionValue(
            method = "getShootInterval()J",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/BurstData;getMinInterval()D"),
            require = 0, expect = 1
    )
    private double albionmastery$scriptBurstInterval(double interval) {
        return GunRateScaling.scaleSeconds(this.shooter, interval);
    }
}

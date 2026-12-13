package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 和服务端一致，不然客户端会按原速排程开火、被服务端拒掉
@Mixin(value = LocalPlayerShoot.class)
public abstract class LocalBurstRateMixin {

    @ModifyExpressionValue(
            method = "getCoolDown(Lcom/tacz/guns/api/item/IGun;Lnet/minecraft/world/item/ItemStack;"
                    + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)J",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/BurstData;getMinInterval()D"),
            require = 0,
            expect = 1
    )
    private double albionmastery$burstCoolDown(double interval) {
        return GunRateScaling.scaleSeconds(Minecraft.getInstance().player, interval);
    }

    @ModifyExpressionValue(
            // 1.1.8 起的 6 参版本；1.1.4～1.1.7 少一个 float，在 forge 模块的 LocalBurstRateMixin114
            method = "doShoot(Lcom/tacz/guns/client/resource/GunDisplayInstance;Lcom/tacz/guns/api/item/IGun;"
                    + "Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;JF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getBurstShootInterval()J"),
            require = 0,
            expect = 1
    )
    private long albionmastery$burstShootInterval(long interval) {
        return GunRateScaling.scaleMillis(Minecraft.getInstance().player, interval);
    }
}

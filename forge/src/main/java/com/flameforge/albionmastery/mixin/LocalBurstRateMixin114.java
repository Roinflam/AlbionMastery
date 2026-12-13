package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.gameplay.LocalPlayerShoot;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// TACZ 1.1.4～1.1.7 的 doShoot 比 1.1.8 起少一个 float
@Mixin(value = LocalPlayerShoot.class, remap = false)
public abstract class LocalBurstRateMixin114 {

    @ModifyExpressionValue(
            method = "doShoot(Lcom/tacz/guns/client/resource/GunDisplayInstance;Lcom/tacz/guns/api/item/IGun;"
                    + "Lnet/minecraft/world/item/ItemStack;Lcom/tacz/guns/resource/pojo/data/gun/GunData;J)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunData;getBurstShootInterval()J"),
            require = 0
    )
    private long albionmastery$burstShootInterval114(long interval) {
        return GunRateScaling.scaleMillis(Minecraft.getInstance().player, interval);
    }
}

package com.flameforge.albionmastery.mixin.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.network.message.send.FireKeyMessage;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareHandling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// GunData.startBolt 拿不到人，由 FireKeyMessage.handleGunBolt 这一层登记；只在 0.8.9.2 档应用
@Mixin(FireKeyMessage.class)
public abstract class SwBoltMixin {

    @WrapOperation(
            method = "handleGunBolt(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/world/item/ItemStack;)V",
            at = @At(value = "INVOKE", target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;startBolt()V"),
            require = 0)
    private void albionmastery$bolt(GunData data, Operation<Void> original, @Local(argsOnly = true) Player player) {
        SuperbWarfareHandling.beginBolt(player);
        try {
            original.call(data);
        } finally {
            SuperbWarfareHandling.endBolt();
        }
    }
}

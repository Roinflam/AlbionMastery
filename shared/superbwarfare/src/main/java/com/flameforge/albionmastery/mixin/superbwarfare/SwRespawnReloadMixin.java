package com.flameforge.albionmastery.mixin.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.event.PlayerEventHandler;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareHandling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 重生自动补满（带创造弹药箱时直接填到弹匣容量）。只在 0.8.9.2 档应用。 */
@Mixin(PlayerEventHandler.class)
public abstract class SwRespawnReloadMixin {

    @WrapOperation(
            method = "handleRespawnReload(Lnet/minecraft/world/entity/player/Player;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private Object albionmastery$magazine(GunData data, GunProp<?, ?> prop, Operation<Object> original,
                                          @Local(argsOnly = true) Player player) {
        return SuperbWarfareHandling.reloadSide(prop, original.call(data, prop), player, data);
    }
}

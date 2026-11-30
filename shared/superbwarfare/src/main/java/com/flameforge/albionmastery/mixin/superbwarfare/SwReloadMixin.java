package com.flameforge.albionmastery.mixin.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.event.GunEventHandler;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareHandling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 换弹和装填：弹匣式换弹的两段时长、逐发装填的各段时长、各处读到的弹匣容量。
 * 这几个方法两端都会跑（物品栏 tick），持枪人是第一个参数；坐在载具里时它是载具，不是玩家，自然不吃特化。
 * 只在 0.8.9.2 档应用：{@code tryStartReload} 在 0.8.9 少一个参数。
 * ReFabricated 里其中五个是静态方法，处理方法写成静态的，两边都挂得上。
 */
@Mixin(GunEventHandler.class)
public abstract class SwReloadMixin {

    @WrapOperation(
            method = {
                    "init(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;)V",
                    "tryStartReload(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;Z)V",
                    "redrawExtraAmmo(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;)V",
                    "startReload(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;)V",
                    "handleGunSingleReload(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;)V",
                    "prepareLoad(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;)V",
                    "iterativeLoad(Lnet/minecraft/world/entity/Entity;Lcom/atsuishio/superbwarfare/data/gun/GunData;)V"
            },
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private static Object albionmastery$reload(GunData data, GunProp<?, ?> prop, Operation<Object> original,
                                        @Local(argsOnly = true) Entity shooter) {
        return SuperbWarfareHandling.reloadSide(prop, original.call(data, prop), shooter, data);
    }
}

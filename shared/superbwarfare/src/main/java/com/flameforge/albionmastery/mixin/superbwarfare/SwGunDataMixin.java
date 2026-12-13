package com.flameforge.albionmastery.mixin.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareHandling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GunData.class)
public abstract class SwGunDataMixin {

    @WrapOperation(
            method = {
                    "reloadAmmo(Lnet/minecraft/world/entity/Entity;Z)V",
                    "changeAmmoConsumer(ILnet/minecraft/world/entity/Entity;)V"
            },
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private Object albionmastery$magazine(GunData data, GunProp<?, ?> prop, Operation<Object> original,
                                          @Local(argsOnly = true) Entity shooter) {
        Object value = original.call(data, prop);
        // 这两个方法里还读拉栓时长，只拿来判断「是不是栓动枪」，不改
        return prop == GunProp.MAGAZINE ? SuperbWarfareHandling.reloadSide(prop, value, shooter, data) : value;
    }

    @WrapOperation(
            method = "startBolt()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private Object albionmastery$boltTime(GunData data, GunProp<?, ?> prop, Operation<Object> original) {
        return SuperbWarfareHandling.boltTime(prop, original.call(data, prop), data);
    }
}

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

/**
 * {@code GunData} 里带持枪人的两处弹匣容量（换弹完成时补满、换弹药种类时补满），和拉栓时长。
 * 只在 0.8.9.2 档应用。
 */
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

    // 拉栓的人由 FireKeyMessage.handleGunBolt 登记，见 SwBoltMixin
    @WrapOperation(
            method = "startBolt()V",
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private Object albionmastery$boltTime(GunData data, GunProp<?, ?> prop, Operation<Object> original) {
        return SuperbWarfareHandling.boltTime(prop, original.call(data, prop), data);
    }
}

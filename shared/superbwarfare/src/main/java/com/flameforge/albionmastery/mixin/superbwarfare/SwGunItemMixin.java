package com.flameforge.albionmastery.mixin.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.data.gun.ShootParameters;
import com.atsuishio.superbwarfare.item.gun.GunItem;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareHandling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 服务端开火后：枪身后坐（把人往后推，客户端那份在 {@link SwClientGunMixin}）和枪声半径。
 * 覆写了 {@code playFireSounds} 又不调父类的枪（哨兵、次级灾变）自己读枪声，这两把不吃枪声倍率。只在 0.8.9.2 档应用。
 */
@Mixin(GunItem.class)
public abstract class SwGunItemMixin {

    @WrapOperation(
            method = "afterShoot(Lcom/atsuishio/superbwarfare/data/gun/ShootParameters;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private Object albionmastery$recoil(GunData data, GunProp<?, ?> prop, Operation<Object> original,
                                        @Local(argsOnly = true) ShootParameters parameters) {
        Object value = original.call(data, prop);
        return prop == GunProp.RECOIL ? SuperbWarfareHandling.shotSide(prop, value, parameters.shooter, data) : value;
    }

    @WrapOperation(
            method = "playFireSounds(Lcom/atsuishio/superbwarfare/data/gun/GunData;Lnet/minecraft/world/entity/Entity;Z)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private Object albionmastery$sound(GunData data, GunProp<?, ?> prop, Operation<Object> original,
                                       @Local(argsOnly = true) Entity shooter) {
        Object value = original.call(data, prop);
        return prop == GunProp.SOUND_RADIUS ? SuperbWarfareHandling.shotSide(prop, value, shooter, data) : value;
    }
}

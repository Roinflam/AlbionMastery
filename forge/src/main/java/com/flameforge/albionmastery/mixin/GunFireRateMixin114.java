package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** TACZ 1.1.4 的射速：这一版 {@code getShootInterval} 还不带枪这个参数，开枪的一定是主手。只在 1.1.4 档应用。 */
@Mixin(value = GunData.class, remap = false)
public abstract class GunFireRateMixin114 {

    @ModifyReturnValue(
            method = "getShootInterval(Lnet/minecraft/world/entity/LivingEntity;Lcom/tacz/guns/api/item/gun/FireMode;)J",
            at = @At("RETURN"), require = 0)
    private long albionmastery$fireRate114(long original, LivingEntity shooter, FireMode fireMode) {
        return TaczSupport.scaleShootInterval(original, shooter,
                shooter == null ? ItemStack.EMPTY : shooter.getMainHandItem());
    }
}

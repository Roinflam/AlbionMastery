package com.flameforge.albionmastery.mixin.pointblank;

import com.flameforge.albionmastery.compat.pointblank.PointBlankHandling;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vicmatskiv.pointblank.feature.FireModeFeature;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 射速。只有客户端的枪状态机取它（两发之间隔多久），服务端收到开火请求不按射速校验，所以只改这一处。
 */
@Mixin(FireModeFeature.class)
public abstract class FireModeFeatureMixin {

    @ModifyReturnValue(method = "getRpm(Lnet/minecraft/world/item/ItemStack;)I", at = @At("RETURN"), require = 0)
    private static int albionmastery$fireRate(int original, ItemStack stack) {
        return PointBlankHandling.rpm(original, stack);
    }
}

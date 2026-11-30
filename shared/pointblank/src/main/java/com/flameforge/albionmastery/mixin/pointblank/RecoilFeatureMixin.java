package com.flameforge.albionmastery.mixin.pointblank;

import com.flameforge.albionmastery.compat.pointblank.PointBlankHandling;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.vicmatskiv.pointblank.feature.RecoilFeature;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 后坐倍率：枪的后坐动画和镜头上跳都乘它，只在客户端取。 */
@Mixin(RecoilFeature.class)
public abstract class RecoilFeatureMixin {

    @ModifyReturnValue(method = "getRecoilModifier(Lnet/minecraft/world/item/ItemStack;)F", at = @At("RETURN"),
            require = 0)
    private static float albionmastery$recoil(float original, ItemStack stack) {
        return PointBlankHandling.recoil(original, stack);
    }
}

package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * TACZ 1.1.4 的散布和弹速。这一版 {@code shootOnce} 按字符串键从配件缓存取属性：
 * 先取 {@code "inaccuracy"} 算腰射散布（第一个 {@code Math.max(FF)F}），开镜时再取 {@code "aim_inaccuracy"}
 * 覆盖掉（第二个），之后 {@code "ammo_speed"} 取弹速。
 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public abstract class GunShootMixin114 {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    // 两个 max 都乘：开镜时第一个的结果会被第二个覆盖，最后用到的值只乘了一次
    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"),
            require = 0
    )
    private float albionmastery$spread(float inaccuracy) {
        return TaczSupport.scaleSpread(getShooter(), getItemStack(), inaccuracy);
    }

    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            slice = @Slice(from = @At(value = "CONSTANT", args = "stringValue=ammo_speed")),
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;getCache"
                            + "(Ljava/lang/String;)Ljava/lang/Object;"),
            require = 0
    )
    private Object albionmastery$bulletSpeed(Object original) {
        return TaczSupport.scaleBulletSpeed(getShooter(), getItemStack(), original);
    }
}

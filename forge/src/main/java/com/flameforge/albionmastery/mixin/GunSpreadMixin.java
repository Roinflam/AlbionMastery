package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

/**
 * 散布特化，TACZ 1.1.7 起的写法：{@code shootOnce} 先按射手姿态从配件缓存取 {@code GunProperties.INACCURACY}，
 * 乘过热系数、过一遍脚本修正，最后 {@code Math.max(0, 散布)}。在这个 max 的结果上乘特化倍率。
 *
 * <p>只在 1.1.7 及以后的版本档应用。更早的版本没有 {@code GunProperties}，切片起点找不到会退化成整段方法，
 * 落到别的 {@code Math.max} 上，所以旧版另写在 {@code GunShootMixin114} / {@code GunShootMixin115}。
 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public abstract class GunSpreadMixin {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lcom/tacz/guns/api/GunProperties;INACCURACY:Lcom/tacz/guns/api/GunProperty;",
                    opcode = Opcodes.GETSTATIC, ordinal = 0)),
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0),
            require = 0
    )
    private float albionmastery$spread(float inaccuracy) {
        return TaczSupport.scaleSpread(getShooter(), getItemStack(), inaccuracy);
    }
}

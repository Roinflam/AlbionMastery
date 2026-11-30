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
 * TACZ 1.1.5～1.1.6 的散布和弹速。这两版 {@code shootOnce} 用各 Modifier 的 {@code ID} 常量当键取属性，
 * 切片从读 {@code InaccuracyModifier.ID} / {@code AmmoSpeedModifier.ID} 开始，之后第一处就是要改的那次。
 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public abstract class GunShootMixin115 {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lcom/tacz/guns/resource/modifier/custom/InaccuracyModifier;ID:Ljava/lang/String;",
                    opcode = Opcodes.GETSTATIC, ordinal = 0)),
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F", ordinal = 0),
            require = 0
    )
    private float albionmastery$spread(float inaccuracy) {
        return TaczSupport.scaleSpread(getShooter(), getItemStack(), inaccuracy);
    }

    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lcom/tacz/guns/resource/modifier/custom/AmmoSpeedModifier;ID:Ljava/lang/String;",
                    opcode = Opcodes.GETSTATIC, ordinal = 0)),
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;getCache"
                            + "(Ljava/lang/String;)Ljava/lang/Object;"),
            require = 0
    )
    private Object albionmastery$bulletSpeed(Object original) {
        return TaczSupport.scaleBulletSpeed(getShooter(), getItemStack(), original);
    }
}

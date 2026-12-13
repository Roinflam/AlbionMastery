package com.flameforge.albionmastery.mixin.tacz;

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

// TACZ 在 shootOnce 里按 GunProperties.AMMO_SPEED 从配件缓存取弹速（配件加成已乘进去），这里在那次调用的返回值上再乘特化倍率
// 切片从读 AMMO_SPEED 常量开始、取之后第一次 getCache(GunProperty)，不会误伤别的属性
// 两端都会开枪（服务端真子弹、客户端预测子弹），各按各的数据算，倍率一样；倍率上限 2.5，再快子弹一 tick 飞太远，碰撞检测会漏
// 只在 1.1.7 及以后的版本档应用，更早的版本按字符串键取属性，见 GunShootMixin114 / GunShootMixin115
@Mixin(value = ModernKineticGunScriptAPI.class)
public abstract class GunBulletSpeedMixin {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    // 缓存里放的是装箱的 Float，原样按 Object 接、按 Object 还
    @ModifyExpressionValue(
            method = "shootOnce(Z)V",
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Lcom/tacz/guns/api/GunProperties;AMMO_SPEED:Lcom/tacz/guns/api/GunProperty;",
                    opcode = Opcodes.GETSTATIC, ordinal = 0)),
            at = @At(value = "INVOKE", ordinal = 0,
                    target = "Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;getCache"
                            + "(Lcom/tacz/guns/api/GunProperty;)Ljava/lang/Object;"),
            require = 0, expect = 1
    )
    private Object albionmastery$bulletSpeed(Object original) {
        return TaczSupport.scaleBulletSpeed(getShooter(), getItemStack(), original);
    }
}

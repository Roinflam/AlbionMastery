package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.client.animation.statemachine.GunAnimationStateContext;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 枪械动画状态机看到的弹匣容量和点射间隔，和实际（服务端）用的保持一致。
 *
 * <ul>
 *     <li>弹匣容量：管式装填的霰弹枪按「最大容量 − 当前弹数」决定逐发装填循环几次。
 *         扩容之后动画按原容量播完就回到待机，服务端却还在一发一发往里装（开火被拒）；缩容时反过来多播几次。</li>
 *     <li>点射间隔：动画里用来控制点射节奏。</li>
 * </ul>
 */
@Mixin(value = GunAnimationStateContext.class)
public abstract class GunAnimationContextMixin {

    @Shadow
    private ItemStack currentGunItem;

    // 外层在没有枪械数据时返回 0，这时不动
    @ModifyReturnValue(method = "getMaxAmmoCount()I", at = @At("RETURN"), require = 0)
    private int albionmastery$maxAmmo(int original) {
        if (original <= 0 || this.currentGunItem == null || Minecraft.getInstance().player == null) {
            return original;
        }
        SpecializationValues values = SpecializationEffects.forStack(Minecraft.getInstance().player,
                this.currentGunItem);
        if (values.magazine() == 1.0D) {
            return original;
        }
        return Math.max(1, (int) Math.round(original * values.magazine()));
    }

    // 点射间隔在 lambda 里按镜头实体读，执行期间把镜头实体登记成射手，由 BurstDataMixin 缩放
    @WrapMethod(method = "getShootInterval()J", require = 0)
    private long albionmastery$burstScope(Operation<Long> original) {
        Entity camera = Minecraft.getInstance().getCameraEntity();
        LivingEntity previous = GunRateScaling.current();
        GunRateScaling.enter(camera instanceof LivingEntity living ? living : null);
        try {
            return original.call();
        } finally {
            if (previous == null) {
                GunRateScaling.exit();
            } else {
                GunRateScaling.enter(previous);
            }
        }
    }
}

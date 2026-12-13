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

// 弹匣容量要和服务端用的一致：管式装填的霰弹枪按最大容量 − 当前弹数决定逐发装填循环几次，扩容后动画按原容量播完就回待机，服务端却还在一发发往里装（开火被拒）；缩容则反过来多播几次
// 点射间隔用来控制动画里的点射节奏，同理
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

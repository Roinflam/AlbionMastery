package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.LivingEntityShoot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// 点射的最小间隔在一个静态 lambda 里读 BurstData.getMinInterval()，拿不到射手
// 所以在外层 getShootCoolDown(long) 执行期间把射手登记到 GunRateScaling，由 BurstDataMixin 在取值处缩放
@Mixin(value = LivingEntityShoot.class)
public abstract class GunBurstRateMixin {

    @Shadow
    @Final
    private LivingEntity shooter;

    @WrapMethod(method = "getShootCoolDown(J)J", require = 0)
    private long albionmastery$burstScope(long timestamp, Operation<Long> original) {
        LivingEntity previous = GunRateScaling.current();
        GunRateScaling.enter(this.shooter);
        try {
            return original.call(timestamp);
        } finally {
            if (previous == null) {
                GunRateScaling.exit();
            } else {
                GunRateScaling.enter(previous);
            }
        }
    }
}

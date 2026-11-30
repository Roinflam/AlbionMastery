package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.GunRateScaling;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.LivingEntityShoot;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 服务端点射冷却按射速特化缩放：这里只负责在算冷却的那段时间里登记射手。
 *
 * <p>点射的「两次点射之间最短隔多久」在一个静态 lambda 里读 {@code BurstData.getMinInterval()}，拿不到射手；
 * 外层的 {@code getShootCoolDown(long)} 执行期间把射手登记到 {@link GunRateScaling}，
 * 由 {@code BurstDataMixin} 在取值处缩放。
 */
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

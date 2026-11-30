package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.weapon.compat.TaczScope;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.LivingEntityDrawGun;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/**
 * 掏枪（切枪）速度按特化缩放。
 *
 * <p>补的是什么：切到枪之后多久能开火，由服务端 {@code LivingEntityDrawGun.getDrawCoolDown()} 算
 * 「枪械数据里的掏枪时长 − 切枪后已过去的时间」，结果同步给客户端（{@code getSynDrawCoolDown}），
 * 客户端开火前查的也是这个同步值。所以只改服务端这一处，两端的判断就一起变了。
 * 掏枪时长在 {@code Optional.map} 的 lambda 里读，这里包住外层方法记下射手，
 * 缩放放在 {@code GunDataMixin} 的 {@code getDrawTime} 上（见 {@link TaczScope}）。
 *
 * <p>收枪（上一把枪放下去）的时间不动：那段是旧武器的事，和手上这把枪练得怎么样无关。
 */
@Mixin(value = LivingEntityDrawGun.class)
public abstract class GunDrawTimeMixin {

    @Shadow
    @Final
    private LivingEntity shooter;

    @WrapMethod(method = "getDrawCoolDown()J", require = 0)
    private long albionmastery$drawScope(Operation<Long> original) {
        LivingEntity previous = TaczScope.enterDraw(this.shooter);
        try {
            return original.call();
        } finally {
            TaczScope.exitDraw(previous);
        }
    }
}

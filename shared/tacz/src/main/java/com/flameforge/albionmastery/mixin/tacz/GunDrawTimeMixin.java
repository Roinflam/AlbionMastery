package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.weapon.compat.TaczScope;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.LivingEntityDrawGun;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

// 切枪后多久能开火由服务端 LivingEntityDrawGun.getDrawCoolDown() 算并同步给客户端，客户端开火前查的也是这个值，所以只改服务端这一处
// 掏枪时长在 Optional.map 的 lambda 里读，这里包住外层方法记下射手，缩放放在 GunDataMixin.getDrawTime 上（见 TaczScope）
// 收枪的时间不动：那段是旧武器的事，和手上这把枪练得怎么样无关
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

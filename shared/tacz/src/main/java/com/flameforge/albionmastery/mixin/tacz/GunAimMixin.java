package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.compat.TaczScope;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.tacz.guns.entity.shooter.LivingEntityAim;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// 开镜：tickAimingProgress 按已过时间 / 开镜耗时推进瞄准进度，耗时取自配件缓存后再做一次 Math.max(0, aimTime)，在这个 max 的结果上乘特化倍率，配件加成已在里面
// 瞄准进度决定散布用哪一档和移速，服务端这份必须改，只改客户端会画面开镜了、子弹却按腰射散布飞；客户端画面上的进度由 LocalAimMixin 用同一个倍率另改一份
// 冲刺：tickSprint 累加的上限就是枪械数据的冲刺时间，上限乘倍率，停跑后要等的时间就跟着缩放
// 上限在 lambda 里读，这里包住 tickSprint 记下射手，缩放放在 GunDataMixin.getSprintTime 上
@Mixin(value = LivingEntityAim.class)
public abstract class GunAimMixin {

    @Shadow
    @Final
    private LivingEntity shooter;

    @ModifyExpressionValue(
            method = "tickAimingProgress()V",
            at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"),
            require = 0, expect = 1
    )
    private float albionmastery$adsTime(float aimTime) {
        double factor = SpecializationEffects.forStack(this.shooter, this.shooter.getMainHandItem()).adsTime();
        return factor == 1.0D ? aimTime : (float) (aimTime * factor);
    }

    @WrapMethod(method = "tickSprint()V", require = 0)
    private void albionmastery$sprintScope(Operation<Void> original) {
        LivingEntity previous = TaczScope.enterSprint(this.shooter);
        try {
            original.call();
        } finally {
            TaczScope.exitSprint(previous);
        }
    }
}

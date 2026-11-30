package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.compat.TaczScope;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 掏枪、冲刺时长的取值方法。只在 {@code GunDrawTimeMixin}、{@code GunAimMixin} 包住的外层方法里
 * 才缩放，别处读到的还是枪械数据里的原值（界面上显示的属性之类）。
 */
@Mixin(value = GunData.class)
public abstract class GunDataMixin {

    @ModifyReturnValue(method = "getDrawTime()F", at = @At("RETURN"), require = 0)
    private float albionmastery$drawTime(float drawTime) {
        LivingEntity shooter = TaczScope.drawShooter();
        if (shooter == null) {
            return drawTime;
        }
        double factor = SpecializationEffects.forStack(shooter, shooter.getMainHandItem()).drawTime();
        return factor == 1.0D ? drawTime : (float) (drawTime * factor);
    }

    @ModifyReturnValue(method = "getSprintTime()F", at = @At("RETURN"), require = 0)
    private float albionmastery$sprintTime(float sprintTime) {
        LivingEntity shooter = TaczScope.sprintShooter();
        if (shooter == null) {
            return sprintTime;
        }
        double factor = SpecializationEffects.forStack(shooter, shooter.getMainHandItem()).sprintTime();
        return factor == 1.0D ? sprintTime : (float) (sprintTime * factor);
    }
}

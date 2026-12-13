package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.event.BowCombatHandler;
import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

// 原版伤害 = 速度 × 基础伤害，箭速特化会连伤害一起放大；射出时只把倍率记在箭上，这里改 onHitEntity 里唯一那次 Mth.clamp 的第一个实参除回去（上下限都是 1，多打上会除两遍）。
// 不在射出时除基础伤害：力量附魔是命中时才加的，除不到它；不在受伤阶段除：传给 hurt 的数会是放大过的，无敌帧、盾牌耐久都会偏大。
@Mixin(AbstractArrow.class)
public abstract class AbstractArrowDamageMixin {

    @ModifyArg(method = "onHitEntity(Lnet/minecraft/world/phys/EntityHitResult;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;clamp(DDD)D"),
            index = 0, expect = 1, allow = 1)
    private double albionmastery$undoSpeedScaleDamage(double damage) {
        double scale = BowCombatHandler.speedScaleOf((AbstractArrow) (Object) this);
        return scale == 1.0D ? damage : damage / scale;
    }
}

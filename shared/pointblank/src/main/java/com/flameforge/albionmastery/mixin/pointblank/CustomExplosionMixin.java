package com.flameforge.albionmastery.mixin.pointblank;

import com.flameforge.albionmastery.compat.pointblank.PointBlankCombat;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vicmatskiv.pointblank.explosion.CustomExplosion;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** 火箭、榴弹的爆炸：它重写了原版的 {@code explode()}，逐个实体调 {@code hurt}，在这一处放大。 */
@Mixin(CustomExplosion.class)
public abstract class CustomExplosionMixin {

    @WrapOperation(method = "explode()V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 0)
    private boolean albionmastery$scaleBlast(Entity target, DamageSource source, float amount,
                                             Operation<Boolean> original) {
        return PointBlankCombat.wrapExplosionHurt(target, source, amount, (t, s, a) -> original.call(t, s, a));
    }
}

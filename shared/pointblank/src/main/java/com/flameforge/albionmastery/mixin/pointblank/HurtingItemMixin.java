package com.flameforge.albionmastery.mixin.pointblank;

import com.flameforge.albionmastery.compat.pointblank.PointBlankCombat;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vicmatskiv.pointblank.item.HurtingItem;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 即时命中、慢速投射物、投掷物打到实体都进 {@code hurtEntity}：进出之间记下这一枪，
 * 里面那次 {@code hurt} 按专精和特化放大、发命中经验。1.9.6～2.2.0、三个平台描述符相同。
 */
@Mixin(HurtingItem.class)
public abstract class HurtingItemMixin {

    @WrapMethod(method = "hurtEntity(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/EntityHitResult;"
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)F", require = 0)
    private float albionmastery$recordShot(LivingEntity shooter, EntityHitResult hit, Entity projectile,
                                           ItemStack gunStack, Operation<Float> original) {
        return PointBlankCombat.wrapHurtEntity(shooter, hit, projectile, gunStack,
                () -> original.call(shooter, hit, projectile, gunStack));
    }

    @WrapOperation(method = "hurtEntity(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/EntityHitResult;"
            + "Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/item/ItemStack;)F",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 0)
    private boolean albionmastery$scaleShot(Entity target, DamageSource source, float amount,
                                            Operation<Boolean> original) {
        return PointBlankCombat.wrapShotHurt(target, source, amount, (t, s, a) -> original.call(t, s, a));
    }
}

package com.flameforge.albionmastery.mixin.pointblank;

import com.flameforge.albionmastery.compat.pointblank.PointBlankSupport;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.vicmatskiv.pointblank.item.GunItem;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 服务端收到开火请求、生成慢速投射物（火箭、榴弹）的那一处：进世界之前给它记上是哪把枪打的。
 * 投射物打中时手上传的是弹药，爆炸又是原版伤害源，只能靠这个标记认枪。
 */
@Mixin(GunItem.class)
public abstract class GunItemFireMixin {

    @WrapOperation(method = "handleClientProjectileFireRequest(Lnet/minecraft/server/level/ServerPlayer;"
            + "Lcom/vicmatskiv/pointblank/item/FireModeInstance;Ljava/util/UUID;IIZDDDDDDIJ)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"),
            require = 0)
    private boolean albionmastery$tagProjectile(Level level, Entity projectile, Operation<Boolean> original) {
        PointBlankSupport.tagProjectile(projectile, (GunItem) (Object) this);
        return original.call(level, projectile);
    }
}

package com.flameforge.albionmastery.mixin;

import net.minecraft.world.entity.projectile.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

// 穿透特化要在箭原有的穿透等级上往上加，原版的 setPierceLevel(byte) 是私有的（读值的 getPierceLevel() 公开），只能走调用器。
@Mixin(AbstractArrow.class)
public interface AbstractArrowInvoker {

    @Invoker("setPierceLevel")
    void albionmastery$setPierceLevel(byte level);
}

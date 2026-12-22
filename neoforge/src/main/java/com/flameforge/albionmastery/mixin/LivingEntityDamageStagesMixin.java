package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.event.damage.DamageStages;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.common.damagesource.DamageContainer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Stack;

// 玩家覆写了 actuallyHurt 且不调 super，另见 PlayerDamageStagesMixin；原因和两个阶段里做什么见 DamageStages
// 数一律从 NeoForge 补进来的伤害容器栈 damageContainers 读写，回调里的 amount 不用；两个注入器各命中一次，多打上会让倍率乘两遍，所以命中数上下限卡死
@Mixin(LivingEntity.class)
public abstract class LivingEntityDamageStagesMixin {

    @Shadow
    protected Stack<DamageContainer> damageContainers;

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Stack;peek()Ljava/lang/Object;", ordinal = 0),
            expect = 1, allow = 1)
    private void albionmastery$hurtStage(DamageSource source, float amount, CallbackInfo ci) {
        DamageStages.hurt((LivingEntity) (Object) this, source, this.damageContainers);
    }

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;setAbsorptionAmount(F)V",
                    shift = At.Shift.AFTER),
            expect = 1, allow = 1)
    private void albionmastery$damageStage(DamageSource source, float amount, CallbackInfo ci) {
        DamageStages.damage((LivingEntity) (Object) this, source, this.damageContainers);
    }
}

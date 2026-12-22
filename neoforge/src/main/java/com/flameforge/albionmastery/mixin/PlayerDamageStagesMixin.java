package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.event.damage.DamageStages;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Player 覆写了 actuallyHurt 且不调 super，两个阶段要在它自己的方法里发（见 LivingEntityDamageStagesMixin、DamageStages）；extends LivingEntity 是为了直接用 NeoForge 补进去的受保护字段 damageContainers
// 伤害阶段的 target 写 Player;setAbsorptionAmount：Player 没覆写它，但编译器按接收者的静态类型写 owner，字节码里就是 Player.setAbsorptionAmount，写 LivingEntity 匹配不到
@Mixin(Player.class)
public abstract class PlayerDamageStagesMixin extends LivingEntity {

    protected PlayerDamageStagesMixin(EntityType<? extends LivingEntity> type, Level level) {
        super(type, level);
    }

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE", target = "Ljava/util/Stack;peek()Ljava/lang/Object;", ordinal = 0),
            expect = 1, allow = 1)
    private void albionmastery$hurtStage(DamageSource source, float amount, CallbackInfo ci) {
        DamageStages.hurt(this, source, this.damageContainers);
    }

    @Inject(method = "actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/player/Player;setAbsorptionAmount(F)V",
                    shift = At.Shift.AFTER),
            expect = 1, allow = 1)
    private void albionmastery$damageStage(DamageSource source, float amount, CallbackInfo ci) {
        DamageStages.damage(this, source, this.damageContainers);
    }
}

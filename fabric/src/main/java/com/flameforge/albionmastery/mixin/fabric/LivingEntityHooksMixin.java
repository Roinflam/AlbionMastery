package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.fabric.FabricHooks;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import javax.annotation.Nullable;

/**
 * 生物身上的钩子。玩家的受伤另在 {@link PlayerHooksMixin}、死亡另在 {@link ServerPlayerMixin}：
 * {@code Player.actuallyHurt} 和 {@code ServerPlayer.die} 都整个重写、不调 super。
 *
 * <p>{@code actuallyHurt} 的 float 局部按类型数序号时参数也算：0 是参数 amount（反复重赋值），
 * 1 是护甲和魔法减免后的值，2 是被吸收掉的量。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityHooksMixin {

    @Shadow
    @Nullable
    protected Player lastHurtByPlayer;

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void albionmastery$hurt(DamageSource source, float ignored, CallbackInfo ci,
                                    @Local(argsOnly = true) LocalFloatRef amount) {
        Float result = FabricHooks.onHurt((LivingEntity) (Object) this, source, amount.get());
        if (result == null) {
            ci.cancel();
        } else if (Float.compare(result, amount.get()) != 0) {
            amount.set(result);
        }
    }

    // 借「被吸收量」存下的位置读当时的伤害，原样放回
    @ModifyVariable(method = "actuallyHurt", at = @At("STORE"), ordinal = 2)
    private float albionmastery$damageFinal(float absorbed, @Local(argsOnly = true) DamageSource source,
                                            @Local(argsOnly = true) float amount) {
        AmEntry.onDamageFinal((LivingEntity) (Object) this, source, amount);
        return absorbed;
    }

    // Forge 的击退事件拿 float 往返一次；没改时原样放回 double，免得白丢精度
    @ModifyVariable(method = "knockback(DDD)V", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private double albionmastery$knockback(double strength) {
        float before = (float) strength;
        float after = AmEntry.onKnockback((LivingEntity) (Object) this, before);
        return Float.compare(after, before) != 0 ? after : strength;
    }

    @Inject(method = "die", at = @At("HEAD"))
    private void albionmastery$die(DamageSource source, CallbackInfo ci) {
        FabricHooks.onDeath((LivingEntity) (Object) this, source);
    }

    @ModifyArg(method = "dropExperience", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/ExperienceOrb;award(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/phys/Vec3;I)V"),
            index = 2)
    private int albionmastery$xpDrop(int experience) {
        FabricHooks.onXpDrop((LivingEntity) (Object) this, this.lastHurtByPlayer, experience);
        return experience;
    }

    // Forge 的 Start 只在「手里有东西、还没在用」那个分支里、记下使用物品之前发
    @Inject(method = "startUsingItem", at = @At("HEAD"))
    private void albionmastery$useItemStart(InteractionHand hand, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        ItemStack stack = self.getItemInHand(hand);
        if (!stack.isEmpty() && !self.isUsingItem()) {
            AmEntry.onUseItemStart(self, stack);
        }
    }

    // 比 Forge 的 Stop 调得多（吃完、切物品也走这里），处理器只在弓弩上重算倍速，结果一样
    @Inject(method = "stopUsingItem", at = @At("HEAD"))
    private void albionmastery$useItemStop(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.isUsingItem()) {
            AmEntry.onUseItemStop(self, self.getUseItem());
        }
    }
}

package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.entry.AmEntry;
import com.flameforge.albionmastery.fabric.FabricHooks;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.ref.LocalFloatRef;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * 玩家的攻击前和受伤两段。{@code Player.actuallyHurt} 不调 super，局部变量的序号同 {@link LivingEntityHooksMixin}。
 */
@Mixin(Player.class)
public abstract class PlayerHooksMixin {

    // Forge 的 AttackEntityEvent 在 attack 第一行，近战挥砍标记要赶在蓄力被重置之前记
    @Inject(method = "attack", at = @At("HEAD"))
    private void albionmastery$attack(Entity target, CallbackInfo ci) {
        AmEntry.onPlayerAttack((Player) (Object) this, target);
    }

    @Inject(method = "actuallyHurt", at = @At("HEAD"), cancellable = true)
    private void albionmastery$hurt(DamageSource source, float ignored, CallbackInfo ci,
                                    @Local(argsOnly = true) LocalFloatRef amount) {
        Float result = FabricHooks.onHurt((Player) (Object) this, source, amount.get());
        if (result == null) {
            ci.cancel();
        } else if (Float.compare(result, amount.get()) != 0) {
            amount.set(result);
        }
    }

    @ModifyVariable(method = "actuallyHurt", at = @At("STORE"), ordinal = 2)
    private float albionmastery$damageFinal(float absorbed, @Local(argsOnly = true) DamageSource source,
                                            @Local(argsOnly = true) float amount) {
        AmEntry.onDamageFinal((Player) (Object) this, source, amount);
        return absorbed;
    }
}

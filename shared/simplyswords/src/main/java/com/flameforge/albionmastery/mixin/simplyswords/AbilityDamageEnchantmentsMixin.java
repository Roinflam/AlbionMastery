package com.flameforge.albionmastery.mixin.simplyswords;

import com.flameforge.albionmastery.compat.simplyswords.AbilityHits;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.sweenus.simplyswords.util.HelperMethods;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 自己 hurt 的技能几乎都先过这一步算附魔加成，伤害源和亲手挥砍一样，只能在这里认
@Mixin(HelperMethods.class)
public abstract class AbilityDamageEnchantmentsMixin {

    @Inject(method = "applyAbilityDamageEnchantments(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/damagesource/DamageSource;F)F",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void albionmastery$abilityDamage(ServerLevel level, ItemStack stack, Entity target,
                                                    DamageSource source, float damage,
                                                    CallbackInfoReturnable<Float> cir) {
        float amount = cir.getReturnValueF();
        float scaled = AbilityHits.onAbilityDamage(stack, target, source, amount);
        if (scaled != amount) {
            cir.setReturnValue(scaled);
        }
    }
}

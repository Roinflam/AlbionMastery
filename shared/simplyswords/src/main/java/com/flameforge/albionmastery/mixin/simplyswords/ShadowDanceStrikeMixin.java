package com.flameforge.albionmastery.mixin.simplyswords;

import com.flameforge.albionmastery.compat.simplyswords.AbilityHits;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.sweenus.simplyswords.world.ShadowstingShadowDanceManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 影舞对玩家放的那一刀直接 hurt(playerAttack)，不过附魔那一步，单独认。
// 只写方法名：1.21.1 那版多一个带调参的重载，真正 hurt 的在它里面；非玩家那个重载走 API，没有 hurt
@Mixin(ShadowstingShadowDanceManager.class)
public abstract class ShadowDanceStrikeMixin {

    @WrapOperation(method = "performWeaponStrike",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"),
            require = 0)
    private static boolean albionmastery$strike(LivingEntity target, DamageSource source, float damage,
                                                Operation<Boolean> original,
                                                @Local(argsOnly = true) ServerPlayer player,
                                                @Local(argsOnly = true) ItemStack stack) {
        AbilityHits.Frame frame = AbilityHits.begin(player, stack, target, damage);
        try {
            return original.call(target, source, frame == null ? damage : frame.damage());
        } finally {
            AbilityHits.end(frame);
        }
    }
}

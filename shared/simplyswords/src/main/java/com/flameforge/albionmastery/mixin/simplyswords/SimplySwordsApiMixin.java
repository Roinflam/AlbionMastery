package com.flameforge.albionmastery.mixin.simplyswords;

import com.flameforge.albionmastery.compat.simplyswords.AbilityHits;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.sweenus.simplyswords.api.SimplySwordsAPI;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 独特武器技能打伤害的几个入口：调用期间记下「玩家 + 武器 + 受击方」，并把传进去的伤害按技能伤害维度缩放。
 * 打伤害的那一句在 lambda 里，所以包整个方法。带 SpellScalingProfile 的两个重载转调这里两个，不另包，免得乘两遍；
 * 带 ServerPlayer 的 applyDelegatedWeaponHit 同理。1.70 之前没有这些方法，require = 0 下整段不生效。
 */
@Mixin(SimplySwordsAPI.class)
public abstract class SimplySwordsApiMixin {

    @WrapMethod(method = "applyDelegatedWeaponHit(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)Z",
            require = 0)
    private static boolean albionmastery$delegatedHit(ItemStack stack, LivingEntity target, LivingEntity owner,
                                                      LivingEntity actor, float damage, Operation<Boolean> original) {
        AbilityHits.Frame frame = AbilityHits.begin(owner, stack, target, damage);
        try {
            return original.call(stack, target, owner, actor, frame == null ? damage : frame.damage());
        } finally {
            AbilityHits.end(frame);
        }
    }

    @WrapMethod(method = "applyEntityWeaponHit(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;F)Z",
            require = 0)
    private static boolean albionmastery$entityHit(ItemStack stack, LivingEntity target, LivingEntity actor,
                                                   float damage, Operation<Boolean> original) {
        AbilityHits.Frame frame = AbilityHits.begin(actor, stack, target, damage);
        try {
            return original.call(stack, target, actor, frame == null ? damage : frame.damage());
        } finally {
            AbilityHits.end(frame);
        }
    }

    @WrapMethod(method = "applyAbilityMagicDamage(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/resources/ResourceLocation;)Z",
            require = 0)
    private static boolean albionmastery$magicDamage(ServerLevel level, LivingEntity actor, ItemStack stack,
                                                     LivingEntity target, float damage, ResourceLocation profile,
                                                     Operation<Boolean> original) {
        AbilityHits.Frame frame = AbilityHits.begin(actor, stack, target, damage);
        try {
            return original.call(level, actor, stack, target, frame == null ? damage : frame.damage(), profile);
        } finally {
            AbilityHits.end(frame);
        }
    }

    @WrapMethod(method = "applyAbilityMagicDamageThroughIframes(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;FLnet/minecraft/resources/ResourceLocation;)Z",
            require = 0)
    private static boolean albionmastery$magicDamageThroughIframes(ServerLevel level, LivingEntity actor,
                                                                   ItemStack stack, LivingEntity target, float damage,
                                                                   ResourceLocation profile,
                                                                   Operation<Boolean> original) {
        AbilityHits.Frame frame = AbilityHits.begin(actor, stack, target, damage);
        try {
            return original.call(level, actor, stack, target, frame == null ? damage : frame.damage(), profile);
        } finally {
            AbilityHits.end(frame);
        }
    }

    // 所有独特武器技能的冷却都从这里取（setWeaponCooldown 也调它）
    @Inject(method = "getEffectiveWeaponCooldownTicks(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/LivingEntity;I)I",
            at = @At("RETURN"), cancellable = true, require = 0)
    private static void albionmastery$cooldown(ItemStack stack, LivingEntity actor, int baseCooldownTicks,
                                               CallbackInfoReturnable<Integer> cir) {
        int ticks = cir.getReturnValueI();
        int scaled = AbilityHits.scaleCooldown(ticks, stack, actor);
        if (scaled != ticks) {
            cir.setReturnValue(scaled);
        }
    }
}

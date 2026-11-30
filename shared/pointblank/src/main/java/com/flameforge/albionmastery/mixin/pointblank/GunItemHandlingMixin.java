package com.flameforge.albionmastery.mixin.pointblank;

import com.flameforge.albionmastery.compat.pointblank.PointBlankHandling;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.vicmatskiv.pointblank.client.GunClientState;
import com.vicmatskiv.pointblank.item.FireModeInstance;
import com.vicmatskiv.pointblank.item.GunItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * 换弹、掏枪、散布、弹匣按特化缩放。只挂 1.9.6～2.2.0 三个平台描述符都一样的成员。
 *
 * <p>换弹、掏枪的时长只在客户端的枪状态机里取（毫秒，换弹每个阶段各取一次）；散布两端都取，
 * 服务端按同一个种子复算弹道，两边乘的是同一个倍率。弹匣没有持枪人，换弹的两个入口带着玩家，进出之间记下来。
 */
@Mixin(GunItem.class)
public abstract class GunItemHandlingMixin {

    @ModifyReturnValue(method = "getReloadingCooldownTime(Lcom/vicmatskiv/pointblank/item/GunItem$ReloadPhase;"
            + "Lnet/minecraft/world/entity/LivingEntity;Lcom/vicmatskiv/pointblank/client/GunClientState;"
            + "Lnet/minecraft/world/item/ItemStack;)J", at = @At("RETURN"), require = 0)
    private long albionmastery$reloadTime(long original, GunItem.ReloadPhase phase, LivingEntity holder,
                                          GunClientState state, ItemStack stack) {
        return PointBlankHandling.reloadTime(original, holder, stack);
    }

    @ModifyReturnValue(method = "getDrawCooldownDuration(Lnet/minecraft/world/entity/LivingEntity;"
            + "Lcom/vicmatskiv/pointblank/client/GunClientState;Lnet/minecraft/world/item/ItemStack;)J",
            at = @At("RETURN"), require = 0)
    private long albionmastery$drawTime(long original, LivingEntity holder, GunClientState state, ItemStack stack) {
        return PointBlankHandling.drawTime(original, holder, stack);
    }

    @ModifyReturnValue(method = "adjustInaccuracy(Lnet/minecraft/world/entity/player/Player;"
            + "Lnet/minecraft/world/item/ItemStack;Z)D", at = @At("RETURN"), require = 0)
    private double albionmastery$spread(double original, Player holder, ItemStack stack, boolean aiming) {
        return PointBlankHandling.spread(original, holder, stack, aiming);
    }

    @ModifyReturnValue(method = "getMaxAmmoCapacity(Lnet/minecraft/world/item/ItemStack;"
            + "Lcom/vicmatskiv/pointblank/item/FireModeInstance;)I", at = @At("RETURN"), require = 0)
    private int albionmastery$magazine(int original, ItemStack stack, FireModeInstance mode) {
        return PointBlankHandling.magazine(original, stack);
    }

    @WrapMethod(method = "canReloadGun(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;"
            + "Lcom/vicmatskiv/pointblank/item/FireModeInstance;)I", require = 0)
    private int albionmastery$canReloadHolder(ItemStack stack, Player player, FireModeInstance mode,
                                              Operation<Integer> original) {
        return PointBlankHandling.withHolder(player, () -> original.call(stack, player, mode));
    }

    @WrapMethod(method = "reloadGun(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/entity/player/Player;"
            + "Lcom/vicmatskiv/pointblank/item/FireModeInstance;)I", require = 0)
    private int albionmastery$reloadHolder(ItemStack stack, Player player, FireModeInstance mode,
                                           Operation<Integer> original) {
        return PointBlankHandling.withHolder(player, () -> original.call(stack, player, mode));
    }
}

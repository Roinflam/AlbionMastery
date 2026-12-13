package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.event.BowCombatHandler;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import net.minecraft.world.item.CrossbowItem;

// 上弦速度不在这里改：拉弦的计时本身已经按特化倍速走了（见 UseItemSpeedMixin），这里再乘就是双份。
// releaseUsing 只有一个 return，开头、结尾各命中一次；没写上限，多打上只是重复记录，结尾第二次进来时记录已经清掉了，不会多退箭。
@Mixin(CrossbowItem.class)
public abstract class CrossbowDrawMixin {

    @Inject(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
            at = @At("HEAD"), expect = 1)
    private void albionmastery$beforeLoad(ItemStack stack, Level level, LivingEntity entity, int timeLeft,
                                          CallbackInfo ci) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            BowCombatHandler.beforeCrossbowLoad(player, stack);
        }
    }

    @Inject(method = "releaseUsing(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;I)V",
            at = @At("RETURN"), expect = 1)
    private void albionmastery$afterLoad(ItemStack stack, Level level, LivingEntity entity, int timeLeft,
                                         CallbackInfo ci) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            BowCombatHandler.afterCrossbowLoad(player, stack);
        }
    }
}

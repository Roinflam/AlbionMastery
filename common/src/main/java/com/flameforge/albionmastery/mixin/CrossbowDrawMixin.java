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

// 上弦速度不在这里改：拉弦计时已经按特化的倍速走了（见 UseItemSpeedMixin），
// releaseUsing 里算出来的已拉 tick 就是缩放过的，这里再乘就是双份。原版方法，名字会被混淆，不能加 remap = false。
@Mixin(CrossbowItem.class)
public abstract class CrossbowDrawMixin {

    @Inject(method = "releaseUsing", at = @At("HEAD"), require = 0)
    private void albionmastery$beforeLoad(ItemStack stack, Level level, LivingEntity entity, int timeLeft,
                                          CallbackInfo ci) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            BowCombatHandler.beforeCrossbowLoad(player, stack);
        }
    }

    @Inject(method = "releaseUsing", at = @At("RETURN"), require = 0)
    private void albionmastery$afterLoad(ItemStack stack, Level level, LivingEntity entity, int timeLeft,
                                         CallbackInfo ci) {
        if (!level.isClientSide() && entity instanceof ServerPlayer player) {
            BowCombatHandler.afterCrossbowLoad(player, stack);
        }
    }
}

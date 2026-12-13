package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.SweetMagicSupport;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import sweetmagic.init.item.magic.SMWand;

// 开一个「谁在放哪张卷轴」的窗口：施法期间生成的弹体和召唤物要记上是哪张卷轴放的，这期间读到的法力消耗、冷却也按这张卷轴的特化缩放（见 SweetMagicCostMixin）
// 挂在法杖类上而不是 IWand 接口：施法逻辑写在接口默认方法里，但 Mixin 不支持往接口里注入；两个入口都是法杖类覆写的原版方法，开发环境叫 use / releaseUsing，正式环境是混淆名，两个都写上；目标是甜蜜魔法的类，remap = false
@Mixin(value = SMWand.class, remap = false)
public abstract class SweetMagicCastMixin {

    @Inject(method = {"use", "m_7203_"}, at = @At("HEAD"), require = 0)
    private void albionmastery$beginUse(Level level, Player player, net.minecraft.world.InteractionHand hand,
                                        CallbackInfoReturnable<?> cir) {
        // 用这次右键实际用的那只手：副手持杖施法在原版里是很常见的玩法
        albionmastery$open(level, player, player.getItemInHand(hand));
    }

    @Inject(method = {"use", "m_7203_"}, at = @At("RETURN"), require = 0)
    private void albionmastery$endUse(Level level, Player player, net.minecraft.world.InteractionHand hand,
                                      CallbackInfoReturnable<?> cir) {
        if (!level.isClientSide()) {
            SweetMagicSupport.finishCast();
        }
    }

    @Inject(method = {"releaseUsing", "m_5551_"}, at = @At("HEAD"), require = 0)
    private void albionmastery$beginRelease(ItemStack stack, Level level, LivingEntity entity, int timeLeft,
                                            CallbackInfo ci) {
        if (entity instanceof Player player) {
            albionmastery$open(level, player, stack);
        }
    }

    @Inject(method = {"releaseUsing", "m_5551_"}, at = @At("RETURN"), require = 0)
    private void albionmastery$endRelease(ItemStack stack, Level level, LivingEntity entity, int timeLeft,
                                          CallbackInfo ci) {
        if (!level.isClientSide()) {
            SweetMagicSupport.finishCast();
        }
    }

    private static void albionmastery$open(Level level, Player player, ItemStack wand) {
        if (level.isClientSide() || player == null || wand == null) {
            return;
        }
        SweetMagicSupport.beginCast(player, wand);
    }
}

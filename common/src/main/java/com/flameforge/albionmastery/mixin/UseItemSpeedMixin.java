package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.mastery.spec.SpecVisualAttributes;
import com.flameforge.albionmastery.weapon.compat.BowSupport;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import net.minecraft.world.InteractionHand;

// 改计数器 useItemRemaining，不改 getUseItemRemainingTicks() 的返回值：updateUsingItem 会把返回值写回字段，缩放后逐 tick 复利
// （1.2 倍拉到第 10 tick「已拉」是 23 不是 12，慢速特化则永远拉不满）。两个注入器各命中一次，上下限卡死，多打上会叠两遍倍速。
@Mixin(LivingEntity.class)
public abstract class UseItemSpeedMixin {

    @Shadow
    protected int useItemRemaining;

    @Shadow
    public abstract boolean isUsingItem();

    @Unique
    private double albionmastery$drawCarry;

    // 挂在 HEAD：同一 tick 里紧接着就是 stack.onUseTick，弩的上弦音效在那里按进度放，先调完计时，音效节奏才对。
    @Inject(method = "updateUsingItem(Lnet/minecraft/world/item/ItemStack;)V", at = @At("HEAD"), expect = 1, allow = 1)
    private void albionmastery$scaleDraw(ItemStack stack, CallbackInfo ci) {
        if (!((Object) this instanceof Player player) || !BowSupport.isBowOrCrossbow(stack)) {
            return;
        }
        if (this.useItemRemaining <= 0) {
            return;
        }
        double speed = albionmastery$drawSpeed(player, stack);
        if (speed == 1.0D) {
            return;
        }

        // 零头攒够一整 tick 才动计数器：倍速 1.3 每 tick 多走 0.3，0.8 则每 tick 回补 0.2
        this.albionmastery$drawCarry += speed - 1.0D;
        int extra = (int) Math.floor(this.albionmastery$drawCarry);
        if (extra == 0) {
            return;
        }
        // 下限留 1：归零之后原版不再调 onUseTick，弩的上弦音效会哑掉；真正的归零交给原版那一下 --。
        // 零头按实际扣掉的还，被上下限夹掉的留到下次再扣，不然慢速特化第一次就白扣一 tick
        int target = Mth.clamp(this.useItemRemaining - extra, 1, stack.getUseDuration(player));
        this.albionmastery$drawCarry -= this.useItemRemaining - target;
        this.useItemRemaining = target;
    }

    // 要判「本来就在用着」：原版的这个方法在已经在用时直接返回，不判的话按着右键时零头会被反复清零，慢速特化就永远补不回那一 tick。
    @Inject(method = "startUsingItem(Lnet/minecraft/world/InteractionHand;)V", at = @At("HEAD"), expect = 1, allow = 1)
    private void albionmastery$resetCarry(InteractionHand hand, CallbackInfo ci) {
        if (!this.isUsingItem()) {
            this.albionmastery$drawCarry = 0.0D;
        }
    }

    @Unique
    private static double albionmastery$drawSpeed(Player player, ItemStack stack) {
        if (SpecializationEffects.hasLocalData(player)) {
            double factor = SpecializationEffects.forWeapon(player, BowSupport.resolve(stack)).drawSpeed();
            return factor > 0.0D && Double.isFinite(factor) ? factor : 1.0D;
        }
        return SpecVisualAttributes.of(player, SpecVisualAttributes.DRAW_SPEED);
    }
}

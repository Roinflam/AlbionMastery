package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 各版本取散布、弹速的写法不同，按版本档分在 GunSpreadMixin、GunBulletSpeedMixin、GunShootMixin114 / GunShootMixin115 里
// 背包直读不用 @Shadow useInventoryAmmo()：1.1.4 没有这个方法，@Shadow 找不到会让整个类加载失败
@Mixin(value = ModernKineticGunScriptAPI.class)
public abstract class GunHandlingMixin {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    // getBoltTime() 返回的是这次拉栓已经过去了多少毫秒，想拉栓快就得让它显得更长，所以除以倍率（同换弹）
    @ModifyReturnValue(method = "getBoltTime()J", at = @At("RETURN"), require = 0)
    private long albionmastery$boltTime(long original) {
        if (original <= 0L) {
            return original;
        }
        double factor = SpecializationEffects.forStack(getShooter(), getItemStack()).boltTime();
        if (factor == 1.0D || factor <= 0.0D) {
            return original;
        }
        return Math.max(1L, Math.round(original / factor));
    }

    // 只在这一发本来就要从弹匣里扣时才省：背包直读的枪扣的是背包弹药，栓动枪和只剩膛内一发的闭膛枪扣的是膛内那发，省了等于不用拉栓，都不省
    // 满足条件时直接返回扣成功而不真去扣，开火流程照常走；只在服务端掷骰，客户端弹药数随物品 NBT 同步
    @Inject(method = "reduceAmmoOnce()Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void albionmastery$ammoSave(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity shooter = getShooter();
        if (shooter == null || shooter.level().isClientSide()) {
            return;
        }
        ItemStack stack = getItemStack();
        double chance = SpecializationEffects.forStack(shooter, stack).ammoSave();
        if (chance <= 0.0D || TaczSupport.usesInventoryAmmo(stack)) {
            return;
        }
        IGun gun = IGun.getIGunOrNull(stack);
        if (gun == null || gun.getCurrentAmmoCount(stack) < 1) {
            return;
        }
        Bolt bolt = TimelessAPI.getCommonGunIndex(gun.getGunId(stack))
                .map(index -> index.getGunData().getBolt())
                .orElse(null);
        if (bolt == null || bolt == Bolt.MANUAL_ACTION) {
            return;
        }
        if (shooter.getRandom().nextDouble() < chance) {
            cir.setReturnValue(true);
        }
    }
}

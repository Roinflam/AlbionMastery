package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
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

/**
 * 拉栓速度、免耗弹、射击推力三项特化效果，挂在 TACZ 的开火 / 拉栓数据入口 {@code ModernKineticGunScriptAPI} 上。
 *
 * <p>散布和弹速在 {@code shootOnce} 里，非官方移植的 1.1.6 取属性的写法和别的版本不同，按版本档分在
 * {@code GunSpreadMixin}、{@code GunBulletSpeedMixin} 和 {@code GunShootMixin115} 里。
 * 射击推力 1.2 才有，移植版上命中 0。
 */
@Mixin(value = ModernKineticGunScriptAPI.class, remap = false)
public abstract class GunHandlingMixin {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    /**
     * 拉栓速度：和换弹一样，{@code getBoltTime()} 返回的是「这次拉栓已经过去了多少毫秒」，
     * 拉栓状态机拿它和枪械数据里的拉栓时长比。想让拉栓快，就让已过去的时间显得更长——除以倍率。
     *
     * @param original 已经过去的毫秒数；0 表示没在拉栓
     * @return 缩放后的毫秒数
     */
    @ModifyReturnValue(method = "getBoltTime()J", at = @At("RETURN"), require = 0, expect = 2)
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

    /**
     * 射击推力：TACZ 1.2.0 开火时按枪械数据把射手往后推一把（{@code applyRecoilPush}，只在服务端，
     * 推完把速度发给客户端）。力度乘后坐力特化的倍率，和镜头后坐用同一个数，
     * 选了「后坐力降低」的玩家被推开的距离也跟着变小。
     *
     * @param strength 按姿态算好的推力
     * @return 缩放后的推力
     */
    @ModifyExpressionValue(
            method = "applyRecoilPush(Lcom/tacz/guns/resource/modifier/AttachmentCacheProperty;IFF)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/tacz/guns/resource/pojo/data/gun/GunRecoilPushData;getFinalStrength(ZZZI)D"),
            require = 0, expect = 0
    )
    private double albionmastery$recoilPush(double strength) {
        double factor = SpecializationEffects.forStack(getShooter(), getItemStack()).recoil();
        if (factor == 1.0D || factor < 0.0D) {
            return strength;
        }
        return strength * factor;
    }

    /**
     * 免耗弹：每发有一定概率不扣弹匣。
     *
     * <p>只在「这一发本来就要从弹匣里扣」的情况下才省：
     * <ul>
     *     <li>背包直读的枪没有弹匣，扣的是背包里的弹药物品，不省；</li>
     *     <li>栓动枪扣的是膛内那一发，省了等于不用拉栓，手感会很怪，不省；</li>
     *     <li>弹匣已经空了、只剩膛内一发的闭膛枪，扣的是膛内那发，不省。</li>
     * </ul>
     * 满足条件时直接返回「扣成功了」而不真去扣，开火流程照常走。只在服务端掷骰，客户端的弹药数随物品 NBT 同步过来。
     *
     * @param cir 回调
     */
    @Inject(method = "reduceAmmoOnce()Z", at = @At("HEAD"), cancellable = true, require = 0, expect = 1)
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

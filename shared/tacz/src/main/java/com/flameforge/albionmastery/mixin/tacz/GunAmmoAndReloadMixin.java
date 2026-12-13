package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.config.SpecializationValues;
import com.flameforge.albionmastery.mastery.spec.SpecializationEffects;
import com.flameforge.albionmastery.weapon.WeaponKeys;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.item.ModernKineticGunScriptAPI;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

// ModernKineticGunScriptAPI 是换弹状态机的数据入口，自带 shooter；AttachmentDataUtils.getAmmoCountWithAttachment 拿不到玩家
// 而特化按玩家算，所以不改那个工具方法，改有玩家上下文的调用点
// 用 MixinExtras 的 @ModifyExpressionValue / @ModifyReturnValue 不用 @Redirect：前者可叠加，别的模组改同一处时各改各的，@Redirect 会抢同一调用点
// TACZ 更新后方法签名可能变，所以 require = 0：注入不上只是特化不生效，不至于模组起不来
@Mixin(value = ModernKineticGunScriptAPI.class)
public abstract class GunAmmoAndReloadMixin {

    @Shadow
    public abstract LivingEntity getShooter();

    @Shadow
    public abstract ItemStack getItemStack();

    // 三个方法都要拦，少一个就前后对不上：只改上限不改「还需装几发」，换弹会在装满原始容量之后就停下来
    // removeAmmoFromMagazine 不读容量，不用拦
    @ModifyExpressionValue(
            method = {"getNeededAmmoAmount()I", "getMaxAmmoCount()I", "putAmmoInMagazine(I)I"},
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment"
                            + "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            require = 0, expect = 3
    )
    private int albionmastery$applyMagazineSpec(int original) {
        SpecializationValues values = SpecializationEffects.forStack(getShooter(), getItemStack());
        if (values.magazine() == 1.0D) {
            return original;
        }
        // 容量必须是正整数：倍率再低也得能装 1 发，否则换弹逻辑会陷在「永远装不满」
        return Math.max(1, (int) Math.round(original * values.magazine()));
    }

    // getReloadTime() 返回的是这次换弹已经过去了多少毫秒，TACZ 拿它和枪械数据里的 feed / cooldown 时长比；想让换弹快就得让已过去的时间显得更长，所以是除以倍率不是乘
    // 只改逻辑上的换弹进度，客户端换弹动画按真实时间播，由 ObjectAnimationRunnerMixin 用同一个倍率另外变速
    @ModifyReturnValue(method = "getReloadTime()J", at = @At("RETURN"), require = 0, expect = 2)
    private long albionmastery$applyReloadSpec(long original) {
        // 0 是「没在换弹」的信号，不能碰
        if (original <= 0L) {
            return original;
        }
        SpecializationValues values = SpecializationEffects.forStack(getShooter(), getItemStack());
        double factor = values.reloadTime();
        if (factor == 1.0D) {
            return original;
        }
        // factor 在网络包读入时已被夹到 [0.05, 20]，不会出现除以 0
        return Math.max(1L, Math.round(original / factor));
    }
}

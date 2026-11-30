package com.flameforge.albionmastery.mixin.superbwarfare;

import com.atsuishio.superbwarfare.data.gun.GunData;
import com.atsuishio.superbwarfare.data.gun.GunProp;
import com.atsuishio.superbwarfare.event.ClientEventHandler;
import com.flameforge.albionmastery.compat.superbwarfare.SuperbWarfareHandling;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * 客户端开火：射速（算开火间隔的 RPM）、散布、后坐。射速和散布都是客户端算好再随开火包发给服务端的，
 * 服务端不按射速限流，只看弹药、换弹、拉栓、过热。只在 0.8.9.2 档应用：0.8.9 还没有 {@code handleGunShoot}。
 *
 * <p>ReFabricated 把 {@code handleGunShoot} 并进了静态的 {@code handleWeaponFire()}，方法体一样（读的属性、两次 lerp 的位置都相同），
 * 两个名字一起写，各平台只对上自己那个。ModifyArg 要求处理方法和目标同为静态或同为实例（WrapOperation 不要求），
 * Forge 的 {@code handleGunShoot} 是实例方法，散布只能拆成两个处理方法。
 */
@Mixin(ClientEventHandler.class)
public abstract class SwClientGunMixin {

    @WrapOperation(
            method = {"handleGunShoot()V", "handleWeaponFire()V", "handleClientShoot()V", "handleGunRecoil()V"},
            at = @At(value = "INVOKE",
                    target = "Lcom/atsuishio/superbwarfare/data/gun/GunData;get(Lcom/atsuishio/superbwarfare/data/gun/GunProp;)Ljava/lang/Object;"),
            require = 0)
    private static Object albionmastery$handling(GunData data, GunProp<?, ?> prop, Operation<Object> original) {
        Object value = original.call(data, prop);
        Player player = Minecraft.getInstance().player;
        return player == null ? value : SuperbWarfareHandling.clientSide(prop, value, player, data);
    }

    // 第二个 lerp 是 gunSpread = lerp(0.14 * times, gunSpread, spread)，第一个是开火键蓄力的插值。
    // 改的是目标值，不改 gunSpread 本身：它每帧往目标值靠，直接乘会逐帧累积
    @ModifyArg(
            method = "handleGunShoot()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;lerp(DDD)D", ordinal = 1),
            index = 2,
            require = 0)
    private double albionmastery$spread(double spread) {
        return albionmastery$spreadFor(spread);
    }

    @ModifyArg(
            method = "handleWeaponFire()V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;lerp(DDD)D", ordinal = 1),
            index = 2,
            require = 0)
    private static double albionmastery$spreadStatic(double spread) {
        return albionmastery$spreadFor(spread);
    }

    private static double albionmastery$spreadFor(double spread) {
        Player player = Minecraft.getInstance().player;
        if (player == null) {
            return spread;
        }
        ItemStack stack = player.getMainHandItem();
        return SuperbWarfareHandling.spread(spread, player, GunData.from(stack), ClientEventHandler.zoomTime);
    }
}

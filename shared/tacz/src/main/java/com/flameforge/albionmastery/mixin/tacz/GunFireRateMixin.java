package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 两发之间隔多久的判断都走 GunData.getShootInterval(射手, 开火模式, 枪)：客户端判能否开下一枪、服务端校验开火包、动画状态机、Lua 脚本
// 它自带射手和物品；在返回值上除以射速倍率，两端一起变，服务端不会把客户端开快的枪当作弊丢掉
// 下限 50 ms（1200 RPM，见 TaczSupport.scaleShootInterval）：全自动是客户端每 tick 尝试开一枪，再短也打不出来，反而让两端冷却校验对不上
// 原本比 50 ms 短的（过热枪加速之类）不动；点射的最小间隔由 BurstData 单独给，在 GunBurstRateMixin、BurstDataMixin 里另算
@Mixin(value = GunData.class)
public abstract class GunFireRateMixin {

    @ModifyReturnValue(
            method = "getShootInterval(Lnet/minecraft/world/entity/LivingEntity;"
                    + "Lcom/tacz/guns/api/item/gun/FireMode;Lnet/minecraft/world/item/ItemStack;)J",
            at = @At("RETURN"), require = 0)
    private long albionmastery$fireRate(long original, LivingEntity shooter, FireMode fireMode, ItemStack gunStack) {
        return TaczSupport.scaleShootInterval(original, shooter, gunStack);
    }
}

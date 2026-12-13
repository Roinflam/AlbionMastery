package com.flameforge.albionmastery.mixin.tacz;

import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 逻辑侧（换弹状态机）在 GunAmmoAndReloadMixin 里改过了，HUD 是另一条取值路径，不补会显示「45 / 30」；读客户端同步缓存而不是本地配置，多人服以服务端为准
// 这里是 1.1.4 和 1.2 的 4 参 handleCacheCount；1.1.5～1.1.8 多一个 boolean，在 forge 模块的 GunHudAmmoMixin115
@Mixin(value = GunHudOverlay.class)
public abstract class GunHudAmmoMixin {

    @ModifyExpressionValue(
            method = "handleCacheCount(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/item/ItemStack;"
                    + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/api/item/IGun;)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment"
                            + "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            require = 0,
            expect = 1
    )
    private static int albionmastery$applyMagazineSpec(int original, LocalPlayer player,
                                                      ItemStack stack) {
        return TaczSupport.scaleMagazine(original, player, stack);
    }
}

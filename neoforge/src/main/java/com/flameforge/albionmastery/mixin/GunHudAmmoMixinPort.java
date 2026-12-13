package com.flameforge.albionmastery.mixin;

import com.flameforge.albionmastery.weapon.compat.TaczSupport;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.tacz.guns.client.gui.overlay.GunHudOverlay;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

// 非官方移植 1.1.6 / 1.1.8 的 handleCacheCount 比 1.2 多一个 boolean 参数
@Mixin(GunHudOverlay.class)
public abstract class GunHudAmmoMixinPort {

    @ModifyExpressionValue(
            method = "handleCacheCount(Lnet/minecraft/client/player/LocalPlayer;Lnet/minecraft/world/item/ItemStack;"
                    + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/api/item/IGun;Z)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lcom/tacz/guns/util/AttachmentDataUtils;getAmmoCountWithAttachment"
                            + "(Lnet/minecraft/world/item/ItemStack;"
                            + "Lcom/tacz/guns/resource/pojo/data/gun/GunData;)I"
            ),
            require = 0
    )
    private static int albionmastery$applyMagazineSpec115(int original, LocalPlayer player, ItemStack stack) {
        return TaczSupport.scaleMagazine(original, player, stack);
    }
}

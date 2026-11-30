package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.platform.fabric.FabricPlatformAttributes;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

// 只有玩家会有特化，和 Forge 版一样只加给玩家
@Mixin(Player.class)
public abstract class PlayerAttributesMixin {

    @Inject(method = "createAttributes", at = @At("RETURN"))
    private static void albionmastery$addAttributes(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
        FabricPlatformAttributes.addToPlayer(cir.getReturnValue());
    }
}

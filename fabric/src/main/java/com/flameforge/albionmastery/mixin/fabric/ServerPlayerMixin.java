package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.fabric.FabricHooks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// ServerPlayer.die 整个重写、不调 super，生物那一处注不到玩家
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMixin {

    @Inject(method = "die", at = @At("HEAD"))
    private void albionmastery$die(DamageSource source, CallbackInfo ci) {
        FabricHooks.onDeath((ServerPlayer) (Object) this, source);
    }
}

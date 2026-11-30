package com.flameforge.albionmastery.mixin.fabric;

import com.flameforge.albionmastery.platform.fabric.FabricHandshake;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.ServerLoginPacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// Fabric API 等全部登录查询都有了回音才调到这里，封禁也在这里踢，此时断开客户端一定收得到原因
@Mixin(ServerLoginPacketListenerImpl.class)
public abstract class ServerLoginPacketListenerMixin {

    @Inject(method = "handleAcceptedLogin", at = @At("HEAD"), cancellable = true)
    private void albionmastery$rejectAfterQueries(CallbackInfo ci) {
        ServerLoginPacketListenerImpl self = (ServerLoginPacketListenerImpl) (Object) this;
        Component reason = FabricHandshake.takeRejection(self);
        if (reason != null) {
            self.disconnect(reason);
            ci.cancel();
        }
    }
}

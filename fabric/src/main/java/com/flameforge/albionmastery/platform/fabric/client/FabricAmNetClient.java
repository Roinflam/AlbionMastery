package com.flameforge.albionmastery.platform.fabric.client;

import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.PacketDef;
import com.flameforge.albionmastery.platform.fabric.FabricAmNet;
import com.flameforge.albionmastery.platform.fabric.FabricHandshake;
import net.fabricmc.fabric.api.client.networking.v1.ClientLoginNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

import java.util.concurrent.CompletableFuture;

/** {@link FabricAmNet} 的客户端一半，只在客户端加载。 */
public final class FabricAmNetClient {

    private FabricAmNetClient() {
    }

    public static void register() {
        // 不回这个的话服务端拿到「没听懂」，当成没装本模组断开；核对由服务端做
        ClientLoginNetworking.registerGlobalReceiver(FabricHandshake.CHANNEL,
                (client, handler, buf, listenerAdder) -> CompletableFuture.completedFuture(
                        FabricHandshake.currentProtocol()));
        ClientPlayNetworking.registerGlobalReceiver(NetworkHandler.CHANNEL_ID, (client, handler, buf, sender) -> {
            PacketDef<?> def = FabricAmNet.lookup(buf.readUnsignedByte(), true);
            if (def == null) {
                return;
            }
            Object message = def.decoder().apply(buf);
            client.execute(() -> def.handleAny(message, null));
        });
    }

    public static void send(Object message) {
        // 进的服务器没装本模组时它不会登记这个频道
        if (ClientPlayNetworking.canSend(NetworkHandler.CHANNEL_ID)) {
            ClientPlayNetworking.send(NetworkHandler.CHANNEL_ID, FabricAmNet.encode(message));
        }
    }
}

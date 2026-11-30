package com.flameforge.albionmastery.platform.fabric.client;

import com.flameforge.albionmastery.network.NetworkHandler;
import com.flameforge.albionmastery.network.PacketDef;
import com.flameforge.albionmastery.platform.fabric.FabricAmNet;
import com.flameforge.albionmastery.platform.fabric.FabricHandshake;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** {@link FabricAmNet} 的客户端一半，只在客户端加载。 */
public final class FabricAmNetClient {

    private FabricAmNetClient() {
    }

    public static void register() {
        // 不回这个的话服务端的握手任务等不到回包，连接会停在配置阶段
        ClientConfigurationNetworking.registerGlobalReceiver(FabricHandshake.Hello.TYPE,
                (hello, context) -> context.responseSender().sendPacket(
                        new FabricHandshake.Reply(NetworkHandler.PROTOCOL_VERSION)));
        for (PacketDef<?> def : NetworkHandler.PACKETS) {
            if (def.toClient()) {
                register(def);
            }
        }
    }

    // Fabric 在客户端主线程上调游戏阶段的处理器
    private static <T extends CustomPacketPayload> void register(PacketDef<T> def) {
        ClientPlayNetworking.registerGlobalReceiver(def.type(), (payload, context) -> def.handler().accept(payload, null));
    }

    public static void send(CustomPacketPayload message) {
        // 进的服务器没装本模组时它不会登记这些包
        if (ClientPlayNetworking.canSend(message.type())) {
            ClientPlayNetworking.send(message);
        }
    }
}
